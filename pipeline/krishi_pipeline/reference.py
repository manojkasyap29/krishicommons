"""Load the curated reference CSVs into the ref_* tables.

Every load is an upsert keyed on the natural key, so running this repeatedly is
safe and only changed rows are written. Reference data is small enough that a full
reload is cheaper than working out a delta — but the upsert still matters, because
the clean layer has foreign keys pointing at these rows and a delete-then-insert
would break them.
"""

from __future__ import annotations

import csv
import logging
from pathlib import Path
from typing import Any

from . import db, keys
from .config import REFERENCE_DIR

log = logging.getLogger(__name__)


def _rows(name: str) -> list[dict[str, str]]:
    path: Path = REFERENCE_DIR / name
    if not path.exists():
        raise FileNotFoundError(f"Reference file missing: {path}")
    with path.open(encoding="utf-8-sig", newline="") as handle:
        return list(csv.DictReader(handle))


def _blank_to_none(value: str | None) -> str | None:
    if value is None:
        return None
    value = value.strip()
    return value or None


def _int_or_none(value: str | None) -> int | None:
    value = _blank_to_none(value)
    return int(value) if value is not None else None


def _upsert(sql: str, params: list[tuple[Any, ...]]) -> int:
    if not params:
        return 0
    with db.connect() as conn, conn.cursor() as cur:
        cur.executemany(sql, params)
        conn.commit()
        return len(params)


def load_zones() -> int:
    return _upsert(
        """
        INSERT INTO ref_zone (zone_id, name, description, rainfall_mm_low, rainfall_mm_high)
             VALUES (%s, %s, %s, %s, %s)
        ON CONFLICT (zone_id) DO UPDATE
                SET name = EXCLUDED.name,
                    description = EXCLUDED.description,
                    rainfall_mm_low = EXCLUDED.rainfall_mm_low,
                    rainfall_mm_high = EXCLUDED.rainfall_mm_high
        """,
        [
            (r["zone_id"], r["name"], _blank_to_none(r.get("description")),
             _int_or_none(r.get("rainfall_mm_low")), _int_or_none(r.get("rainfall_mm_high")))
            for r in _rows("zones.csv")
        ],
    )


def load_districts() -> int:
    return _upsert(
        """
        INSERT INTO ref_district_zone (state, district, zone_id)
             VALUES (%s, %s, %s)
        ON CONFLICT (state, district) DO UPDATE SET zone_id = EXCLUDED.zone_id
        """,
        [(r["state"].strip(), r["district"].strip(), r["zone_id"].strip())
         for r in _rows("districts.csv")],
    )


def load_seasons() -> int:
    return _upsert(
        """
        INSERT INTO ref_season (season, name, month_from, month_to)
             VALUES (%s, %s, %s, %s)
        ON CONFLICT (season) DO UPDATE
                SET name = EXCLUDED.name,
                    month_from = EXCLUDED.month_from,
                    month_to = EXCLUDED.month_to
        """,
        [(r["season"], r["name"], int(r["month_from"]), int(r["month_to"]))
         for r in _rows("seasons.csv")],
    )


def load_stages() -> int:
    return _upsert(
        """
        INSERT INTO ref_crop_stage (stage_id, name, sort_order)
             VALUES (%s, %s, %s)
        ON CONFLICT (stage_id) DO UPDATE
                SET name = EXCLUDED.name, sort_order = EXCLUDED.sort_order
        """,
        [(r["stage_id"], r["name"], int(r["sort_order"])) for r in _rows("stages.csv")],
    )


def load_crops() -> int:
    return _upsert(
        """
        INSERT INTO ref_crop (crop_id, canonical_name, scientific_name, category)
             VALUES (%s, %s, %s, %s)
        ON CONFLICT (crop_id) DO UPDATE
                SET canonical_name = EXCLUDED.canonical_name,
                    scientific_name = EXCLUDED.scientific_name,
                    category = EXCLUDED.category
        """,
        [(r["crop_id"], r["canonical_name"], _blank_to_none(r.get("scientific_name")),
          r["category"]) for r in _rows("crops.csv")],
    )


def load_crop_synonyms() -> int:
    return _upsert(
        """
        INSERT INTO ref_crop_synonym (crop_id, synonym, language, kind)
             VALUES (%s, %s, %s, %s)
        ON CONFLICT (synonym, language) DO UPDATE
                SET crop_id = EXCLUDED.crop_id, kind = EXCLUDED.kind
        """,
        [(r["crop_id"], r["synonym"].strip(), r["language"].strip(), r["kind"].strip())
         for r in _rows("crop_synonyms.csv")],
    )


def load_crop_calendar() -> int:
    """Replaced wholesale: the natural key here is the whole row, so an upsert would
    accumulate stale windows instead of correcting them."""
    rows = _rows("crop_calendar.csv")
    with db.connect() as conn, conn.cursor() as cur:
        cur.execute("DELETE FROM ref_crop_calendar")
        cur.executemany(
            """
            INSERT INTO ref_crop_calendar
                   (crop_id, zone_id, season, stage_id,
                    days_from_sowing_low, days_from_sowing_high)
                 VALUES (%s, %s, %s, %s, %s, %s)
            """,
            [(r["crop_id"], _blank_to_none(r.get("zone_id")), _blank_to_none(r.get("season")),
              r["stage_id"], int(r["days_from_sowing_low"]), int(r["days_from_sowing_high"]))
             for r in rows],
        )
        conn.commit()
    return len(rows)


def load_all() -> dict[str, int]:
    """Order matters: zones and crops before anything that references them."""
    counts = {
        "zones": load_zones(),
        "seasons": load_seasons(),
        "stages": load_stages(),
        "crops": load_crops(),
        "districts": load_districts(),
        "crop_synonyms": load_crop_synonyms(),
        "crop_calendar": load_crop_calendar(),
    }
    keys.clear_caches()
    log.info("reference loaded: %s", counts)
    return counts
