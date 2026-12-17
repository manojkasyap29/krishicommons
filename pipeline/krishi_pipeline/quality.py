"""Data quality checks.

Findings are recorded, not raised. A single malformed district in a 400,000-row
Kisan Call Centre extract should not abort the load — but it must not vanish
either, so every check writes a row to ``data_quality_result`` and the run carries
a visible outcome. Only a ``fail`` on a check marked ``blocking`` stops a pipeline.

Each check is a SQL expression returning one number, compared against a threshold.
Keeping them declarative means a new check is a row in a list, and the report that
goes in the dissertation is a single query over one table.
"""

from __future__ import annotations

import logging
from collections.abc import Sequence
from dataclasses import dataclass

from . import db

log = logging.getLogger(__name__)


@dataclass(frozen=True)
class Check:
    name: str
    target_table: str
    sql: str
    # Observed value must satisfy: observed <= threshold (for 'max') or
    # observed >= threshold (for 'min').
    comparison: str
    threshold: float
    blocking: bool = False
    detail: str = ""


@dataclass(frozen=True)
class Finding:
    check: Check
    observed: float
    outcome: str  # pass | warn | fail


def run_checks(checks: Sequence[Check], batch_id: int | None = None) -> list[Finding]:
    findings: list[Finding] = []
    for check in checks:
        observed = db.scalar(check.sql)
        observed = float(observed if observed is not None else 0)

        if check.comparison == "max":
            ok = observed <= check.threshold
        elif check.comparison == "min":
            ok = observed >= check.threshold
        else:
            raise ValueError(f"Unknown comparison: {check.comparison}")

        outcome = "pass" if ok else ("fail" if check.blocking else "warn")
        findings.append(Finding(check=check, observed=observed, outcome=outcome))

        db.execute(
            """
            INSERT INTO data_quality_result
                   (batch_id, check_name, target_table, outcome, observed,
                    threshold, detail)
                 VALUES (%s, %s, %s, %s, %s, %s, %s)
            """,
            (batch_id, check.name, check.target_table, outcome, observed,
             check.threshold, check.detail or None),
        )
        log.info("check %s: %s (observed=%s threshold=%s)",
                 check.name, outcome, observed, check.threshold)

    blocking_failures = [f for f in findings if f.outcome == "fail"]
    if blocking_failures:
        names = ", ".join(f.check.name for f in blocking_failures)
        raise RuntimeError(f"Blocking data quality failure: {names}")
    return findings


# --------------------------------------------------------------- the check sets

KCC_CHECKS: tuple[Check, ...] = (
    Check(
        name="kcc_question_not_blank",
        target_table="cln_kcc_query",
        sql="SELECT count(*) FROM cln_kcc_query WHERE question IS NULL OR btrim(question) = ''",
        comparison="max", threshold=0, blocking=True,
        detail="A query with no question text cannot be retrieved against or evaluated.",
    ),
    Check(
        name="kcc_crop_resolution_rate",
        target_table="cln_kcc_query",
        sql="""
            SELECT CASE WHEN count(*) = 0 THEN 1
                        ELSE count(*) FILTER (WHERE crop_id IS NOT NULL)::numeric / count(*)
                   END
              FROM cln_kcc_query WHERE raw_crop_text IS NOT NULL
        """,
        comparison="min", threshold=0.70,
        detail="Share of rows whose crop text resolved to a canonical crop. A drop here "
               "usually means the synonym table needs new local names, not that the "
               "source changed.",
    ),
    Check(
        name="kcc_zone_resolution_rate",
        target_table="cln_kcc_query",
        sql="""
            SELECT CASE WHEN count(*) = 0 THEN 1
                        ELSE count(*) FILTER (WHERE zone_id IS NOT NULL)::numeric / count(*)
                   END
              FROM cln_kcc_query WHERE district IS NOT NULL
        """,
        comparison="min", threshold=0.80,
        detail="Share of rows placed in an agro-climatic zone. Unmapped districts make "
               "a row unretrievable by region, which defeats the point.",
    ),
    Check(
        name="kcc_no_future_dates",
        target_table="cln_kcc_query",
        sql="SELECT count(*) FROM cln_kcc_query WHERE asked_on > current_date",
        comparison="max", threshold=0,
        detail="A question asked tomorrow means a date parsed with the wrong format.",
    ),
)

PRICE_CHECKS: tuple[Check, ...] = (
    Check(
        name="price_modal_within_band",
        target_table="cln_market_price",
        sql="""
            SELECT count(*) FROM cln_market_price
             WHERE modal_price IS NOT NULL AND min_price IS NOT NULL
               AND max_price IS NOT NULL
               AND (modal_price < min_price OR modal_price > max_price)
        """,
        comparison="max", threshold=0,
        detail="Modal price outside its own min/max band: a column mapping error.",
    ),
    Check(
        name="price_non_negative",
        target_table="cln_market_price",
        sql="SELECT count(*) FROM cln_market_price WHERE min_price < 0 OR max_price < 0",
        comparison="max", threshold=0, blocking=True,
        detail="Negative prices are never a real observation.",
    ),
)

SERVING_CHECKS: tuple[Check, ...] = (
    Check(
        name="every_document_has_a_chunk",
        target_table="kb_document",
        sql="""
            SELECT count(*) FROM kb_document d
             WHERE NOT EXISTS (SELECT 1 FROM kb_chunk c WHERE c.doc_id = d.doc_id)
        """,
        comparison="max", threshold=0,
        detail="A document with no chunks is invisible to retrieval — it exists but can "
               "never be found, which is worse than not ingesting it.",
    ),
    Check(
        name="chunks_embedded",
        target_table="kb_chunk",
        sql="""
            SELECT CASE WHEN count(*) = 0 THEN 1
                        ELSE count(*) FILTER (WHERE embedding IS NOT NULL)::numeric / count(*)
                   END
              FROM kb_chunk
        """,
        comparison="min", threshold=0.99,
        detail="Unembedded chunks are reachable by keyword only, so recall quietly "
               "halves for exactly the multilingual queries vectors were added for.",
    ),
    Check(
        name="documents_have_applicability",
        target_table="kb_document_context",
        sql="""
            SELECT CASE WHEN count(*) = 0 THEN 1
                        ELSE count(*) FILTER (
                                 WHERE EXISTS (SELECT 1 FROM kb_document_context x
                                                WHERE x.doc_id = d.doc_id)
                             )::numeric / count(*)
                   END
              FROM kb_document d
        """,
        comparison="min", threshold=0.85,
        detail="A document with no context row matches every regional filter. A few are "
               "legitimately national; most are a resolution failure.",
    ),
)
