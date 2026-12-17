"""ICAR / KVK / state department advisories and packages of practice.

These are the authoritative agronomy documents, and they arrive as PDFs — often
scanned, often two-column, often with the useful part inside a table. Parsing them
is unglamorous and is most of the work, which is exactly why it belongs in the
pipeline rather than being hand-copied into a seed file.

A document enters as ``research_backed`` only when it comes from a named
institutional source. The applicability is read from the document itself where it
says so (most state packages of practice state their zone), and left unset
otherwise — an advisory with no stated region matches every filter, which is weak
evidence, not strong.
"""

from __future__ import annotations

import hashlib
import logging
import re
from collections.abc import Iterator
from pathlib import Path
from typing import Any

from .. import db
from ..config import RAW_DIR
from ..runner import Batch

log = logging.getLogger(__name__)

SOURCE_KEY = "advisory"

# "Zone 10", "Eastern Dry Zone", "Zone-5" — state packages of practice label their
# applicability in the header far more often than people expect.
ZONE_HINT = re.compile(r"\b(?:agro[- ]?climatic\s+)?zone[\s\-:]*([0-9]{1,2}|[ivxIVX]+)\b")
SEASON_HINT = re.compile(r"\b(kharif|rabi|zaid|summer|monsoon)\b", re.IGNORECASE)


def extract_files(batch: Batch, folder: str | Path = "advisories",
                  ) -> Iterator[tuple[str, dict[str, Any]]]:
    """Read every PDF in a folder into staging, one row per page.

    Page-level rather than document-level on purpose: a 200-page package of
    practice is not one unit of meaning, and keeping pages separate means the
    chunker has real boundaries to work with instead of inventing them.
    """
    try:
        import pdfplumber
    except ImportError as exc:  # pragma: no cover - dependency guard
        raise RuntimeError(
            "pdfplumber is required for advisory ingestion: pip install pdfplumber"
        ) from exc

    root = Path(folder)
    if not root.is_absolute():
        root = RAW_DIR / root
    if not root.exists():
        raise FileNotFoundError(
            f"No advisory folder at {root}. Put source PDFs there (git-ignored)."
        )

    pdfs = sorted(root.glob("**/*.pdf"))
    if not pdfs:
        log.warning("no PDFs found under %s", root)

    for pdf_path in pdfs:
        digest = hashlib.sha256(pdf_path.read_bytes()).hexdigest()[:16]
        with pdfplumber.open(pdf_path) as pdf:
            for page_number, page in enumerate(pdf.pages, start=1):
                text = (page.extract_text() or "").strip()
                if len(text) < 80:
                    # Covers, dividers and image-only pages. A scanned advisory needs
                    # OCR, which is a separate step and a separate decision.
                    batch.reject(f"{pdf_path.name} p{page_number}: no extractable text")
                    continue
                yield f"{digest}|p{page_number}", {
                    "file_name": pdf_path.name,
                    "relative_path": str(pdf_path.relative_to(root)),
                    "page": page_number,
                    "page_count": len(pdf.pages),
                    "text": text,
                }
        batch.watermark = pdf_path.name


def _guess_zone(text: str) -> str | None:
    """Read a zone number out of the page if it states one."""
    match = ZONE_HINT.search(text)
    if not match:
        return None
    token = match.group(1)
    if token.isdigit():
        number = int(token)
        if 1 <= number <= 15:
            return f"ACZ{number:02d}"
    return None


def _guess_season(text: str) -> str | None:
    match = SEASON_HINT.search(text)
    if not match:
        return None
    word = match.group(1).lower()
    return {"summer": "zaid", "monsoon": "kharif"}.get(word, word)


def transform(batch: Batch) -> int:
    """Staging -> kb_document + kb_document_context.

    Advisories skip the clean layer: there is no tabular fact to normalise, the
    useful output is the text itself. They go straight to serving, with their
    applicability recorded as ``parsed`` rather than ``stated`` so the ranker knows
    a regex put it there, not a scientist.
    """
    from .. import keys

    rows = db.query(
        """
        SELECT source_row_id, payload FROM stg_record
         WHERE source_key = %s
           AND NOT EXISTS (SELECT 1 FROM kb_document d
                            WHERE d.origin_type = 'advisory'
                              AND d.origin_id = stg_record.source_row_id)
        """,
        (SOURCE_KEY,),
    )

    written = 0
    with db.connect() as conn, conn.cursor() as cur:
        for row in rows:
            payload = row["payload"]
            text = payload.get("text") or ""
            title = f"{payload.get('file_name')} — page {payload.get('page')}"

            cur.execute(
                """
                INSERT INTO kb_document
                       (origin_type, origin_id, title, source_name, language,
                        evidence_level)
                     VALUES ('advisory', %s, %s, %s, 'en', 'research_backed')
                ON CONFLICT (origin_type, origin_id, language) DO NOTHING
                  RETURNING doc_id
                """,
                (row["source_row_id"], title[:400], payload.get("file_name")),
            )
            result = cur.fetchone()
            if result is None:
                continue
            doc_id = result[0]
            written += 1

            # One chunk per page here; the chunker splits long pages further.
            cur.execute(
                """
                INSERT INTO kb_chunk (doc_id, chunk_index, content, content_hash)
                     VALUES (%s, 0, %s, md5(%s))
                ON CONFLICT (doc_id, chunk_index) DO NOTHING
                """,
                (doc_id, text, text),
            )

            zone_id = _guess_zone(text)
            season = _guess_season(text)
            crop_id = None
            # Only take a crop when the page names exactly one — a package of
            # practice covering twelve crops should not be keyed to whichever is
            # mentioned first.
            mentioned = {
                c for c in (keys.resolve_crop(word) for word in set(text.split()))
                if c
            }
            if len(mentioned) == 1:
                crop_id = mentioned.pop()

            if any((crop_id, zone_id, season)):
                cur.execute(
                    """
                    INSERT INTO kb_document_context
                           (doc_id, crop_id, zone_id, season, confidence)
                         VALUES (%s, %s, %s, %s, 'parsed')
                    """,
                    (doc_id, crop_id, zone_id, season),
                )
        conn.commit()

    batch.rows_written += written
    log.info("advisory transform wrote %s documents", written)
    return written
