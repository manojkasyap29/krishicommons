"""Airflow DAG for the nightly pipeline.

Calls exactly the same functions as the CLI — the orchestrator schedules work, it does
not contain any. That is deliberate: a pipeline whose logic lives inside DAG tasks can
only be run and debugged through Airflow, and an orchestrator you cannot run locally
is an orchestrator you cannot debug.

Task order follows the data dependencies:

    load_reference ──▶ ingest_kcc ──┐
                   ──▶ ingest_prices ├──▶ build_serving ──▶ embed ──▶ quality_gate
                   ──▶ ingest_weather┘

Reference data first, always: crop and zone resolution is what the ingests depend on,
and resolving against a stale synonym table is how a district quietly stops matching.
"""

from __future__ import annotations

import sys
from datetime import datetime, timedelta
from pathlib import Path

from airflow import DAG
from airflow.operators.python import PythonOperator

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))

DEFAULT_ARGS = {
    "owner": "krishi-commons",
    "retries": 2,
    "retry_delay": timedelta(minutes=10),
    # Loads are idempotent, so a retry is always safe. Without that property
    # retries would be how duplicate rows get created.
    "depends_on_past": False,
}


def _load_reference() -> None:
    from krishi_pipeline import reference
    reference.load_all()


def _ingest_kcc() -> None:
    from krishi_pipeline import quality, runner
    from krishi_pipeline.sources import kcc

    with runner.batch("kcc") as batch:
        runner.stage_rows(batch, kcc.extract_api(batch))
        kcc.transform(batch)
        quality.run_checks(quality.KCC_CHECKS, batch.batch_id)


def _ingest_prices() -> None:
    from krishi_pipeline import quality, runner
    from krishi_pipeline.sources import agmarknet

    with runner.batch("agmarknet") as batch:
        runner.stage_rows(batch, agmarknet.extract_api(batch))
        agmarknet.transform(batch)
        quality.run_checks(quality.PRICE_CHECKS, batch.batch_id)


def _ingest_weather() -> None:
    from krishi_pipeline import runner
    from krishi_pipeline.sources import weather

    with runner.batch("weather") as batch:
        runner.stage_rows(batch, weather.extract_api(batch, days=7))
        weather.transform(batch)


def _build_serving() -> None:
    from krishi_pipeline import runner, serving

    with runner.batch("serving") as batch:
        serving.rebuild_all(batch)


def _embed() -> None:
    from krishi_pipeline import embed, quality, runner

    with runner.batch("embed") as batch:
        written = embed.embed_pending(batch)
        if written:
            embed.reindex()
        quality.run_checks(quality.SERVING_CHECKS, batch.batch_id)


with DAG(
    dag_id="krishi_commons_pipeline",
    description="Ingest, key, chunk, embed and quality-check the knowledge corpus",
    start_date=datetime(2026, 1, 1),
    schedule="0 2 * * *",      # 02:00, after the day's KCC export lands
    catchup=False,
    max_active_runs=1,         # the embedding step is the bottleneck; no overlap
    default_args=DEFAULT_ARGS,
    tags=["krishi", "rag", "etl"],
) as dag:

    load_reference = PythonOperator(task_id="load_reference",
                                    python_callable=_load_reference)
    ingest_kcc = PythonOperator(task_id="ingest_kcc", python_callable=_ingest_kcc)
    ingest_prices = PythonOperator(task_id="ingest_prices",
                                   python_callable=_ingest_prices)
    ingest_weather = PythonOperator(task_id="ingest_weather",
                                    python_callable=_ingest_weather)
    build_serving = PythonOperator(task_id="build_serving",
                                   python_callable=_build_serving)
    embed_chunks = PythonOperator(task_id="embed", python_callable=_embed)

    load_reference >> [ingest_kcc, ingest_prices, ingest_weather] >> build_serving
    build_serving >> embed_chunks
