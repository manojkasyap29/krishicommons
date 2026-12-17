"""District daily weather.

Used to put an answer in context — "you are three weeks into a dry spell, so hold
the top dressing" — never to forecast anything ourselves. Forecasting is IMD's job
and getting it wrong here would be both useless and dangerous.

Open-Meteo is the default because it needs no key and no registration, which keeps
the pipeline runnable by anyone who clones the repository. The district centroid is
taken from the reference mapping; district-level is as fine as this platform goes.
"""

from __future__ import annotations

import logging
from collections.abc import Iterator
from datetime import date, timedelta
from typing import Any

import requests
from tenacity import retry, stop_after_attempt, wait_exponential

from .. import db
from ..runner import Batch
from .base import first_present

log = logging.getLogger(__name__)

SOURCE_KEY = "weather"
API_URL = "https://archive-api.open-meteo.com/v1/archive"

# District centroids for the districts most represented in the seeded content.
# Extend as the corpus grows; an unlisted district simply has no weather context.
DISTRICT_POINTS: dict[tuple[str, str], tuple[float, float]] = {
    ("Karnataka", "Kolar"): (13.136, 78.129),
    ("Karnataka", "Bengaluru Rural"): (13.228, 77.575),
    ("Karnataka", "Mandya"): (12.523, 76.896),
    ("Karnataka", "Dakshina Kannada"): (12.871, 74.880),
    ("Kerala", "Alappuzha"): (9.498, 76.338),
    ("Kerala", "Thrissur"): (10.527, 76.214),
    ("Kerala", "Idukki"): (9.849, 76.977),
    ("Telangana", "Rangareddy"): (17.247, 78.231),
    ("Maharashtra", "Pune"): (18.521, 73.855),
    ("Maharashtra", "Nashik"): (19.997, 73.790),
    ("Tamil Nadu", "Coimbatore"): (11.004, 76.962),
}


@retry(stop=stop_after_attempt(3), wait=wait_exponential(multiplier=2, min=2, max=20))
def _fetch(lat: float, lon: float, start: date, end: date) -> dict[str, Any]:
    response = requests.get(
        API_URL,
        params={
            "latitude": lat, "longitude": lon,
            "start_date": start.isoformat(), "end_date": end.isoformat(),
            "daily": "precipitation_sum,temperature_2m_min,temperature_2m_max",
            "timezone": "Asia/Kolkata",
        },
        timeout=60,
    )
    response.raise_for_status()
    return response.json()


def extract_api(batch: Batch, days: int = 90,
                districts: list[tuple[str, str]] | None = None
                ) -> Iterator[tuple[str, dict[str, Any]]]:
    end = date.today() - timedelta(days=1)
    start = end - timedelta(days=days)
    targets = districts or list(DISTRICT_POINTS)

    for state, district in targets:
        point = DISTRICT_POINTS.get((state, district))
        if point is None:
            batch.reject(f"no centroid for {state}/{district}")
            continue
        payload = _fetch(point[0], point[1], start, end)
        daily = payload.get("daily", {})
        for index, day in enumerate(daily.get("time", [])):
            record = {
                "state": state,
                "district": district,
                "observed_on": day,
                "rainfall_mm": daily.get("precipitation_sum", [None] * (index + 1))[index],
                "temp_min_c": daily.get("temperature_2m_min", [None] * (index + 1))[index],
                "temp_max_c": daily.get("temperature_2m_max", [None] * (index + 1))[index],
            }
            yield f"{state}|{district}|{day}", record
    batch.watermark = end.isoformat()


def transform(batch: Batch) -> int:
    from .. import keys

    rows = db.query(
        """
        SELECT source_row_id, payload FROM stg_record
         WHERE source_key = %s
           AND NOT EXISTS (SELECT 1 FROM cln_weather_daily w
                            WHERE w.source_row_id = stg_record.source_row_id)
        """,
        (SOURCE_KEY,),
    )

    written = 0
    with db.connect() as conn, conn.cursor() as cur:
        for row in rows:
            payload = row["payload"]
            state = first_present(payload, "state")
            district = first_present(payload, "district")
            observed_on = first_present(payload, "observed_on")
            if not (state and district and observed_on):
                batch.reject("incomplete weather row")
                continue
            cur.execute(
                """
                INSERT INTO cln_weather_daily
                       (source_row_id, batch_id, observed_on, state, district, zone_id,
                        rainfall_mm, temp_min_c, temp_max_c)
                     VALUES (%s, %s, %s, %s, %s, %s, %s, %s, %s)
                ON CONFLICT (source_row_id) DO NOTHING
                """,
                (row["source_row_id"], batch.batch_id, observed_on, state, district,
                 keys.resolve_zone(state, district),
                 payload.get("rainfall_mm"), payload.get("temp_min_c"),
                 payload.get("temp_max_c")),
            )
            written += cur.rowcount
        conn.commit()

    batch.rows_written += written
    return written
