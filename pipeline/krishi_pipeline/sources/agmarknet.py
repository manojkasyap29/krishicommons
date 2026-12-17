"""Daily mandi prices (Agmarknet, via data.gov.in).

Not knowledge, and deliberately handled differently from everything else here: a
price is a fact with a timestamp, not guidance. It never becomes a kb_document and
is never embedded — a vector search over numbers would be a worse way to answer
"what is tomato selling for in Kolar" than a two-line SQL query.

It earns its place because it is the question farmers actually ask most often, and
because answering it exactly costs nothing once the ingestion exists.
"""

from __future__ import annotations

import csv
import logging
from collections.abc import Iterator
from datetime import datetime
from pathlib import Path
from typing import Any

import requests
from tenacity import retry, stop_after_attempt, wait_exponential

from .. import db
from ..config import RAW_DIR, settings
from ..runner import Batch
from .base import first_present

log = logging.getLogger(__name__)

SOURCE_KEY = "agmarknet"
DEFAULT_RESOURCE_ID = "9ef84268-d588-465a-a308-a864a43d0070"
API_URL = "https://api.data.gov.in/resource/{resource_id}"
PAGE_SIZE = 1000


@retry(stop=stop_after_attempt(4), wait=wait_exponential(multiplier=2, min=2, max=30))
def _fetch_page(resource_id: str, api_key: str, offset: int) -> dict[str, Any]:
    response = requests.get(
        API_URL.format(resource_id=resource_id),
        params={"api-key": api_key, "format": "json",
                "limit": PAGE_SIZE, "offset": offset},
        timeout=60,
    )
    response.raise_for_status()
    return response.json()


def _row_id(record: dict[str, Any], index: int) -> str:
    parts = [
        first_present(record, "arrival_date", "Arrival_Date", "date") or "",
        first_present(record, "state", "State") or "",
        first_present(record, "market", "Market") or "",
        first_present(record, "commodity", "Commodity") or "",
        first_present(record, "variety", "Variety") or "",
        first_present(record, "grade", "Grade") or "",
    ]
    composite = "|".join(parts).strip("|")
    return composite if composite.replace("|", "") else f"row-{index}"


def extract_api(batch: Batch, resource_id: str | None = None,
                max_rows: int | None = None) -> Iterator[tuple[str, dict[str, Any]]]:
    config = settings()
    if not config.data_gov_api_key:
        raise RuntimeError("DATA_GOV_IN_API_KEY is not set.")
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
    file_path = Path(path)
    if not file_path.is_absolute():
        file_path = RAW_DIR / file_path
    with file_path.open(encoding="utf-8-sig", newline="") as handle:
        for index, record in enumerate(csv.DictReader(handle)):
            if max_rows and index >= max_rows:
                break
            yield _row_id(record, index), record
    batch.watermark = file_path.name


def _parse_date(raw: str | None):
    if not raw:
        return None
    text = raw.strip().split(" ")[0].replace("/", "-")
    for fmt in ("%d-%m-%Y", "%Y-%m-%d", "%d-%m-%y"):
        try:
            return datetime.strptime(text, fmt).date()
        except ValueError:
            continue
    return None


def _number(raw: str | None) -> float | None:
    if not raw:
        return None
    try:
        return float(str(raw).replace(",", "").strip())
    except ValueError:
        return None


def transform(batch: Batch) -> int:
    from .. import keys

    rows = db.query(
        """
        SELECT source_row_id, payload
          FROM stg_record
         WHERE source_key = %s
           AND NOT EXISTS (SELECT 1 FROM cln_market_price p
                            WHERE p.source_row_id = stg_record.source_row_id)
        """,
        (SOURCE_KEY,),
    )

    written = 0
    with db.connect() as conn, conn.cursor() as cur:
        for row in rows:
            payload = row["payload"]
            priced_on = _parse_date(
                first_present(payload, "arrival_date", "Arrival_Date", "date"))
            commodity = first_present(payload, "commodity", "Commodity")
            state = first_present(payload, "state", "State")
            market = first_present(payload, "market", "Market")

            if not (priced_on and commodity and state and market):
                batch.reject(f"incomplete price row: {row['source_row_id'][:60]}")
                continue

            cur.execute(
                """
                INSERT INTO cln_market_price
                       (source_row_id, batch_id, priced_on, state, district, market,
                        crop_id, raw_commodity, variety, grade,
                        min_price, max_price, modal_price)
                     VALUES (%s, %s, %s, %s, %s, %s, %s, %s, %s, %s, %s, %s, %s)
                ON CONFLICT (source_row_id) DO NOTHING
                """,
                (row["source_row_id"], batch.batch_id, priced_on, state,
                 first_present(payload, "district", "District"), market,
                 keys.resolve_crop(commodity), commodity,
                 first_present(payload, "variety", "Variety"),
                 first_present(payload, "grade", "Grade"),
                 _number(first_present(payload, "min_price", "Min_Price")),
                 _number(first_present(payload, "max_price", "Max_Price")),
                 _number(first_present(payload, "modal_price", "Modal_Price"))),
            )
            written += cur.rowcount
        conn.commit()

    batch.rows_written += written
    log.info("agmarknet transform wrote %s clean rows", written)
    return written
