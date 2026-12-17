"""Chunk embedding.

Runs on ONNX through ``fastembed`` rather than PyTorch, for two practical reasons:
it installs on any Python a student actually has (including 3.14, where torch wheels
lag), and it runs acceptably on a laptop CPU. Nothing here needs a GPU.

Default model: ``sentence-transformers/paraphrase-multilingual-MiniLM-L12-v2``
— 384 dimensions, matching ``kb_chunk.embedding vector(384)``, and multilingual,
which is the point. A monolingual English model would silently fail the only queries
this project exists to serve.

If you need stronger Indic coverage, ``intfloat/multilingual-e5-large`` is markedly
better on Kannada and Malayalam, but it is 1024-dimensional: that needs a migration
altering the column and a full re-embed. ``_assert_dimension`` refuses to write
mismatched vectors rather than letting them fail one row at a time.

Only chunks with ``embedding IS NULL`` are processed, and ``serving.py`` nulls the
vector whenever a chunk's text changes — so a nightly run re-embeds exactly what
moved and nothing else.
"""

from __future__ import annotations

import logging
from typing import Any

from . import db
from .config import settings
from .runner import Batch

log = logging.getLogger(__name__)

DEFAULT_MODEL = "sentence-transformers/paraphrase-multilingual-MiniLM-L12-v2"

_model: Any = None
_model_name: str | None = None


def get_model() -> Any:
    """Load the embedding model once per process. First call downloads it."""
    global _model, _model_name
    name = settings().embedding_model
    if name == "intfloat/multilingual-e5-small":
        # Not published as ONNX by fastembed. Fall back rather than crash, and say so.
        log.warning(
            "%s is not available through fastembed; using %s instead "
            "(same 384 dimensions). Set EMBEDDING_MODEL to silence this.",
            name, DEFAULT_MODEL,
        )
        name = DEFAULT_MODEL

    if _model is None or _model_name != name:
        from fastembed import TextEmbedding

        log.info("loading embedding model %s", name)
        _model = TextEmbedding(model_name=name)
        _model_name = name
    return _model


def _column_dimension() -> int:
    """The declared width of kb_chunk.embedding, read from the catalogue."""
    return int(db.scalar(
        """
        SELECT atttypmod
          FROM pg_attribute
         WHERE attrelid = 'kb_chunk'::regclass
           AND attname  = 'embedding'
        """
    ))


def _assert_dimension(vector_length: int) -> None:
    declared = _column_dimension()
    if vector_length != declared:
        raise RuntimeError(
            f"Model produces {vector_length}-dimensional vectors but "
            f"kb_chunk.embedding is vector({declared}). Either set EMBEDDING_MODEL to a "
            f"{declared}-dimensional model, or add a migration altering the column and "
            f"re-embed everything: a mixed-dimension index returns silently wrong "
            f"neighbours."
        )


def embed_pending(batch: Batch, limit: int | None = None,
                  batch_size: int = 32) -> int:
    """Embed every chunk that has no vector yet."""
    rows = db.query(
        """
        SELECT c.chunk_id, c.content, d.language
          FROM kb_chunk c
          JOIN kb_document d ON d.doc_id = c.doc_id
         WHERE c.embedding IS NULL
         ORDER BY c.chunk_id
         LIMIT %s
        """,
        (limit or 1000000,),
    )
    if not rows:
        log.info("nothing to embed")
        return 0

    model = get_model()
    written = 0
    checked = False

    for start in range(0, len(rows), batch_size):
        window = rows[start:start + batch_size]
        texts = [r["content"] for r in window]
        vectors = list(model.embed(texts))

        if not checked:
            _assert_dimension(len(vectors[0]))
            checked = True

        with db.connect() as conn, conn.cursor() as cur:
            cur.executemany(
                """
                UPDATE kb_chunk
                   SET embedding = %s::vector, embedded_at = now()
                 WHERE chunk_id = %s
                """,
                [(f"[{','.join(f'{v:.6f}' for v in vector)}]", row["chunk_id"])
                 for row, vector in zip(window, vectors)],
            )
            conn.commit()
        written += len(window)
        batch.rows_read += len(window)
        log.info("embedded %s/%s chunks", written, len(rows))

    batch.rows_written += written
    return written


def embed_query(text: str) -> list[float]:
    """Embed one query string, for retrieval."""
    return list(next(iter(get_model().embed([text]))))


def reindex() -> None:
    """Rebuild the IVFFlat index and refresh planner statistics.

    IVFFlat picks its centroids when the index is built, so an index created against
    an empty table is useless — and one built when the corpus was a tenth of its
    current size is merely bad. Rebuilding after a bulk load is not optional.

    ``lists`` is set from the row count using the usual rule of thumb (rows/1000,
    floored at 10), because a fixed 100 is wrong at both ends of the range.
    """
    count = int(db.scalar("SELECT count(*) FROM kb_chunk WHERE embedding IS NOT NULL") or 0)
    if count == 0:
        log.warning("no embedded chunks; skipping reindex")
        return

    lists = max(10, min(1000, count // 1000))
    log.info("rebuilding ivfflat index over %s chunks with lists=%s", count, lists)
    with db.connect(autocommit=True) as conn, conn.cursor() as cur:
        cur.execute("DROP INDEX IF EXISTS idx_chunk_embedding")
        cur.execute(
            f"""
            CREATE INDEX idx_chunk_embedding ON kb_chunk
                 USING ivfflat (embedding vector_cosine_ops) WITH (lists = {lists})
            """
        )
        cur.execute("ANALYZE kb_chunk")
