"""Batch lifecycle and idempotent loading.

Two guarantees the rest of the pipeline relies on:

1. **Every run is recorded.** A batch row is opened before anything is read and
   closed with a status, counts and a watermark. "Where did this row come from and
   when" is answerable for machine-ingested data the same way the knowledge cards
   answer it for human contributions.

2. **Re-running changes nothing.** Staging is keyed on (source_key, source_row_id)
   and upserted on a payload hash, so loading the same file twice writes the same
   rows once. This matters more than it sounds: the fix for almost every pipeline
   bug is "run it again", and that is only safe if re-running is free.
"""

from __future__ import annotations

import hashlib
import json
import logging
from collections.abc import Iterable, Iterator
from contextlib import contextmanager
from dataclasses import dataclass, field
from typing import Any

import psycopg

from . import db

log = logging.getLogger(__name__)


def payload_hash(payload: dict[str, Any]) -> str:
    """Stable hash of a payload: sorted keys, so key order never forces a rewrite."""
    blob = json.dumps(payload, sort_keys=True, ensure_ascii=False, default=str)
    return hashlib.sha256(blob.encode("utf-8")).hexdigest()


@dataclass
class Batch:
    """An open ingest batch. Counts are updated by the loader, not by hand."""

    batch_id: int
    source_key: str
    rows_read: int = 0
    rows_written: int = 0
    rows_rejected: int = 0
    watermark: str | None = None
    notes: list[str] = field(default_factory=list)

    def reject(self, reason: str) -> None:
        self.rows_rejected += 1
        if len(self.notes) < 25:  # keep the note readable, not a full error log
            self.notes.append(reason)


@contextmanager
def batch(source_key: str) -> Iterator[Batch]:
    """Open a batch, and close it as succeeded or failed whatever happens."""
    batch_id = db.scalar(
        "INSERT INTO ingest_batch (source_key) VALUES (%s) RETURNING batch_id",
        (source_key,),
    )
    current = Batch(batch_id=batch_id, source_key=source_key)
    log.info("batch %s opened for %s", batch_id, source_key)
    try:
        yield current
    except Exception as exc:
        db.execute(
            """
            UPDATE ingest_batch
               SET status = 'failed', finished_at = now(), error_message = %s,
                   rows_read = %s, rows_written = %s, rows_rejected = %s
             WHERE batch_id = %s
            """,
            (str(exc)[:2000], current.rows_read, current.rows_written,
             current.rows_rejected, batch_id),
        )
        log.exception("batch %s failed", batch_id)
        raise
    else:
        db.execute(
            """
            UPDATE ingest_batch
               SET status = 'succeeded', finished_at = now(),
                   rows_read = %s, rows_written = %s, rows_rejected = %s,
                   watermark = %s, notes = %s
             WHERE batch_id = %s
            """,
            (current.rows_read, current.rows_written, current.rows_rejected,
             current.watermark, "; ".join(current.notes) or None, batch_id),
        )
        if current.watermark:
            db.execute(
                """
                INSERT INTO ingest_watermark (source_key, watermark)
                     VALUES (%s, %s)
                ON CONFLICT (source_key)
                  DO UPDATE SET watermark = EXCLUDED.watermark, updated_at = now()
                """,
                (current.source_key, current.watermark),
            )
        log.info(
            "batch %s done: read=%s written=%s rejected=%s",
            batch_id, current.rows_read, current.rows_written, current.rows_rejected,
        )


def last_watermark(source_key: str) -> str | None:
    """Where the previous successful run of this source stopped."""
    return db.scalar(
        "SELECT watermark FROM ingest_watermark WHERE source_key = %s", (source_key,)
    )


def stage_rows(
    current: Batch,
    rows: Iterable[tuple[str, dict[str, Any]]],
    chunk_size: int = 1000,
) -> int:
    """Upsert (source_row_id, payload) pairs into staging.

    ``ON CONFLICT ... WHERE payload_hash IS DISTINCT FROM`` means an unchanged row
    is not rewritten at all: the second run of an unchanged file reports zero
    writes, which is both faster and a useful signal that nothing moved upstream.
    """
    written = 0
    buffer: list[tuple[int, str, str, str, str]] = []

    def flush(conn: psycopg.Connection) -> int:
        if not buffer:
            return 0
        with conn.cursor() as cur:
            cur.executemany(
                """
                INSERT INTO stg_record
                       (batch_id, source_key, source_row_id, payload_hash, payload)
                     VALUES (%s, %s, %s, %s, %s::jsonb)
                ON CONFLICT (source_key, source_row_id) DO UPDATE
                        SET payload      = EXCLUDED.payload,
                            payload_hash = EXCLUDED.payload_hash,
                            batch_id     = EXCLUDED.batch_id,
                            ingested_at  = now()
                      WHERE stg_record.payload_hash IS DISTINCT FROM EXCLUDED.payload_hash
                """,
                buffer,
            )
            affected = cur.rowcount
        conn.commit()
        buffer.clear()
        return max(affected, 0)

    with db.connect() as conn:
        for source_row_id, payload in rows:
            current.rows_read += 1
            if not source_row_id:
                current.reject("row with no source id")
                continue
            buffer.append((
                current.batch_id,
                current.source_key,
                str(source_row_id),
                payload_hash(payload),
                json.dumps(payload, ensure_ascii=False, default=str),
            ))
            if len(buffer) >= chunk_size:
                written += flush(conn)
        written += flush(conn)

    current.rows_written += written
    return written
