"""Kisan Call Centre query data.

Farmers ring 1800-180-1551 and an agriculture graduate answers; the question, the
answer, the crop, the district and the date are logged. India has published that log
on data.gov.in for years, which makes it the single most valuable asset available to
this project, for two different reasons:

1. **Seed corpus.** Real answers to real questions, by people whose job is giving
   them. Launching with these means the knowledge base is useful before a single
   person posts.

2. **Evaluation set.** The questions were not written by us, so a held-out slice is
   an honest test of retrieval. Any benchmark built from questions we invented would
   be measuring our own imagination.

The answers are not gospel — they are one officer's reply, under time pressure, often
abbreviated. They enter the knowledge base as ``expert_reviewed`` at best, never as
``research_backed``, and the evidence label travels with them.
"""

from __future__ import annotations

import csv
import logging
from collections.abc import Iterator
from datetime import date, datetime
from pathlib import Path
from typing import Any

import requests
from tenacity import retry, stop_after_attempt, wait_exponential

from .. import db
from ..config import RAW_DIR, settings
from ..runner import Batch
from .base import first_present

log = logging.getLogger(__name__)

SOURCE_KEY = "kcc"

# data.gov.in exposes each dataset as a resource id. KCC is published per month and
# the ids change with every release, so this is a default rather than a constant —
# pass resource_id= to target a specific month.
DEFAULT_RESOURCE_ID = "5c2f62fe-5afa-4119-a499-fec9d604d5bd"
API_URL = "https://api.data.gov.in/resource/{resource_id}"
PAGE_SIZE = 1000


# --------------------------------------------------------------------- extract

@retry(stop=stop_after_attempt(4), wait=wait_exponential(multiplier=2, min=2, max=30))
def _fetch_page(resource_id: str, api_key: str, offset: int) -> dict[str, Any]:
    """One page from data.gov.in. Retried: the endpoint times out under load."""
    response = requests.get(
        API_URL.format(resource_id=resource_id),
        params={"api-key": api_key, "format": "json",
                "limit": PAGE_SIZE, "offset": offset},
        timeout=60,
    )
    response.raise_for_status()
    return response.json()


def extract_api(batch: Batch, resource_id: str | None = None,
                max_rows: int | None = None) -> Iterator[tuple[str, dict[str, Any]]]:
    """Page through the data.gov.in API."""
    config = settings()
    if not config.data_gov_api_key:
        raise RuntimeError(
            "DATA_GOV_IN_API_KEY is not set. Register free at data.gov.in, or use "
            "`extract-file` with a downloaded CSV instead."
        )
    resource_id = resource_id or DEFAULT_RESOURCE_ID
    offset = 0
    while True:
        page = _fetch_page(resource_id, config.data_gov_api_key, offset)
        records = page.get("records", [])
        if not records:
            break
        for index, record in enumerate(records):
            yield _row_id(record, offset + index), record
        offset += len(records)
        batch.watermark = str(offset)
        if max_rows and offset >= max_rows:
            break


def extract_file(batch: Batch, path: str | Path,
                 max_rows: int | None = None) -> Iterator[tuple[str, dict[str, Any]]]:
    """Read a CSV downloaded by hand from data.gov.in.

    The usual path in practice: the bulk download is far faster than paging the API,
    and it works without a key. Files live under data/raw/ which is git-ignored.
    """
    file_path = Path(path)
    if not file_path.is_absolute():
        file_path = RAW_DIR / file_path
    if not file_path.exists():
        raise FileNotFoundError(f"No such file: {file_path}")

    with file_path.open(encoding="utf-8-sig", newline="") as handle:
        for index, record in enumerate(csv.DictReader(handle)):
            if max_rows and index >= max_rows:
                break
            yield _row_id(record, index), record
    batch.watermark = file_path.name


def _row_id(record: dict[str, Any], fallback_index: int) -> str:
    """Stable identity for a KCC row.

    The export has no primary key, so identity is composed from the fields that
    together make a call unique. Falling back to the row index would make the load
    non-idempotent across re-downloads, which is exactly what staging exists to
    prevent — so the composite comes first and the index is a last resort.
    """
    parts = [
        first_present(record, "StateName", "state_name", "State", "state") or "",
        first_present(record, "DistrictName", "district_name", "District", "district") or "",
        first_present(record, "CreatedOn", "created_on", "QueryDate", "query_date") or "",
        (first_present(record, "QueryText", "query_text", "questions", "Query") or "")[:120],
    ]
    composite = "|".join(parts).strip("|")
    return composite if composite.replace("|", "") else f"row-{fallback_index}"


# ------------------------------------------------------------------- transform

def _parse_date(raw: str | None) -> date | None:
    """KCC dates arrive in several formats across releases."""
    if not raw:
        return None
    text = raw.strip().split(" ")[0].replace("/", "-")
    for fmt in ("%d-%m-%Y", "%Y-%m-%d", "%d-%m-%y", "%m-%d-%Y"):
        try:
            return datetime.strptime(text, fmt).date()
        except ValueError:
            continue
    return None


def transform(batch: Batch) -> int:
    """Staging -> cln_kcc_query, resolving the common key row by row.

    Resolution happens in Python rather than SQL because it is a judgement call with
    fallbacks (exact, then head-of-string, then trigram), and because a miss has to
    be countable: the quality checks measure what share of rows resolved, which is
    how an unmapped district or a missing local crop name gets noticed.
    """
    from .. import keys  # imported late: resolution needs reference data loaded

    rows = db.query(
        """
        SELECT source_row_id, payload
          FROM stg_record
         WHERE source_key = %s
           AND NOT EXISTS (
                 SELECT 1 FROM cln_kcc_query c
                  WHERE c.source_row_id = stg_record.source_row_id
               )
        """,
        (SOURCE_KEY,),
    )

    written = 0
    with db.connect() as conn, conn.cursor() as cur:
        for row in rows:
            payload = row["payload"]
            question = first_present(
                payload, "QueryText", "query_text", "questions", "Query", "question")
            if not question:
                batch.reject(f"no question text: {row['source_row_id'][:60]}")
                continue

            answer = first_present(
                payload, "KccAns", "kcc_answer", "answers", "Answer", "answer")
            state = first_present(payload, "StateName", "state_name", "State", "state")
            district = first_present(
                payload, "DistrictName", "district_name", "District", "district")
            raw_crop = first_present(payload, "Crop", "crop", "CropName", "crop_name")
            asked_on = _parse_date(first_present(
                payload, "CreatedOn", "created_on", "QueryDate", "query_date"))
            category = first_present(
                payload, "Category", "category", "QueryType", "sector")

            key = keys.resolve(
                crop_text=raw_crop, state=state, district=district, when=asked_on
            )

            cur.execute(
                """
                INSERT INTO cln_kcc_query
                       (source_row_id, batch_id, asked_on, state, district,
                        crop_id, zone_id, season, category, question, answer,
                        raw_crop_text, language)
                     VALUES (%s, %s, %s, %s, %s, %s, %s, %s, %s, %s, %s, %s, %s)
                ON CONFLICT (source_row_id) DO NOTHING
                """,
                (row["source_row_id"], batch.batch_id, asked_on, state, district,
                 key.crop_id, key.zone_id, key.season, category, question, answer,
                 raw_crop, "en"),
            )
            written += cur.rowcount
        conn.commit()

    batch.rows_written += written
    log.info("kcc transform wrote %s clean rows", written)
    return written
