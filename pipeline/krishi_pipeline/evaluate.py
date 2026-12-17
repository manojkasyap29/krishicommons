"""Evaluation.

This is the part most student projects skip, and it is the part that turns "we built
a RAG system" into a result. Four things are measured:

    recall@k         was a relevant document retrieved at all, in the top k
    MRR              how high up the first relevant document was
    region_correct   were the cited sources actually valid for the asked region
                     — this project's own metric, and the one that matters here
    latency          milliseconds per question

and they are measured across several retrieval variants, so the claim "filtering by
agro-climatic zone improves answers" is a number rather than an assertion.

**An honest limitation, stated up front.** The default question set is held-out Kisan
Call Centre queries, and the ground-truth document for each is the record that same
call produced. Those records are indexed with their question text included, which
helps real users (someone asking a similar question matches it) but makes this a
*known-item* task: the benchmark is optimistic about absolute recall. It is still
sound for comparing variants, because every variant faces the same advantage. For an
absolute number, use ``--answer-only``, which reindexes the evaluation documents with
the officer's answer alone and makes retrieval a genuine semantic match.
"""

from __future__ import annotations

import logging
import statistics
import time
from dataclasses import dataclass

from . import db, retrieval

log = logging.getLogger(__name__)


# -------------------------------------------------------------- build the set

def build_from_kcc(limit: int = 200, holdout_fraction: float = 1.0) -> int:
    """Turn answered KCC queries into evaluation questions with ground truth.

    Only rows that produced a serving document are usable: without one there is
    nothing to call a correct retrieval.
    """
    rows = db.query(
        """
        SELECT q.id, q.question, q.answer, q.crop_id, q.zone_id, q.season,
               q.state, q.district, d.doc_id
          FROM cln_kcc_query q
          JOIN kb_document d ON d.origin_type = 'kcc_answer'
                            AND d.origin_id = q.source_row_id
         WHERE q.answer IS NOT NULL AND length(q.answer) >= 40
         ORDER BY q.id
         LIMIT %s
        """,
        (limit,),
    )

    written = 0
    with db.connect() as conn, conn.cursor() as cur:
        for row in rows:
            cur.execute(
                """
                INSERT INTO eval_question
                       (origin, question, reference_answer, crop_id, zone_id, season,
                        state, district, language)
                     VALUES ('kcc_holdout', %s, %s, %s, %s, %s, %s, %s, 'en')
                  RETURNING question_id
                """,
                (row["question"], row["answer"], row["crop_id"], row["zone_id"],
                 row["season"], row["state"], row["district"]),
            )
            question_id = cur.fetchone()[0]
            # Grade 3: this is the document the call actually produced.
            cur.execute(
                """
                INSERT INTO eval_relevance (question_id, doc_id, grade, judged_by)
                     VALUES (%s, %s, 3, 'kcc_ground_truth')
                ON CONFLICT (question_id, doc_id) DO NOTHING
                """,
                (question_id, row["doc_id"]),
            )
            written += 1
        conn.commit()

    log.info("built %s evaluation questions from KCC", written)
    return written


def clear_eval_questions() -> None:
    db.execute("DELETE FROM eval_question")


# ------------------------------------------------------------------ metrics

@dataclass
class QuestionResult:
    question_id: int
    retrieved: list[int]
    relevant: set[int]
    region_correct: bool | None
    latency_ms: int

    @property
    def recall_at_k(self) -> float:
        if not self.relevant:
            return 0.0
        return len(self.relevant & set(self.retrieved)) / len(self.relevant)

    @property
    def reciprocal_rank(self) -> float:
        for position, doc_id in enumerate(self.retrieved, start=1):
            if doc_id in self.relevant:
                return 1.0 / position
        return 0.0


def _region_correct(doc_ids: list[int], zone_id: str | None) -> bool | None:
    """Were the retrieved documents valid for the asked zone?

    This project's own metric. A document counts as valid if it states this zone, or
    states no zone at all (general guidance). It counts as wrong if it states a
    *different* zone — which is precisely the failure mode the whole design exists to
    prevent, and which a recall score cannot see.

    Returns None when the question has no zone, since there is then nothing to be
    right or wrong about.
    """
    if zone_id is None or not doc_ids:
        return None

    wrong = db.scalar(
        """
        SELECT count(*)
          FROM kb_document_context x
         WHERE x.doc_id = ANY(%s)
           AND x.zone_id IS NOT NULL
           AND x.zone_id <> %s
           AND NOT EXISTS (
                 SELECT 1 FROM kb_document_context y
                  WHERE y.doc_id = x.doc_id
                    AND (y.zone_id = %s OR y.zone_id IS NULL)
               )
        """,
        (doc_ids, zone_id, zone_id),
    )
    return int(wrong or 0) == 0


# --------------------------------------------------------------- run a variant

def run_variant(variant: str, k: int = 5, limit: int | None = None,
                notes: str | None = None) -> int:
    """Run every evaluation question through one retrieval variant."""
    if variant not in retrieval.VARIANTS:
        raise ValueError(f"Unknown variant: {variant}")

    questions = db.query(
        """
        SELECT question_id, question, crop_id, zone_id, season, state, district, language
          FROM eval_question ORDER BY question_id LIMIT %s
        """,
        (limit or 100000,),
    )
    if not questions:
        raise RuntimeError("No evaluation questions. Run: build-eval-set")

    run_id = db.scalar(
        "INSERT INTO eval_run (variant, notes) VALUES (%s, %s) RETURNING run_id",
        (variant, notes),
    )

    for question in questions:
        context = retrieval.AskerContext(
            state=question["state"], district=question["district"],
            crop_text=question["crop_id"], language=question["language"],
        )
        started = time.perf_counter()
        hits, _ = retrieval.search(question["question"], context,
                                   variant=variant, limit=k)
        latency_ms = int((time.perf_counter() - started) * 1000)

        retrieved = [h.doc_id for h in hits]
        relevant = {
            r["doc_id"] for r in db.query(
                "SELECT doc_id FROM eval_relevance WHERE question_id = %s AND grade >= 2",
                (question["question_id"],),
            )
        }
        result = QuestionResult(
            question_id=question["question_id"], retrieved=retrieved,
            relevant=relevant,
            region_correct=_region_correct(retrieved, question["zone_id"]),
            latency_ms=latency_ms,
        )

        db.execute(
            """
            INSERT INTO eval_result
                   (run_id, question_id, retrieved_doc_ids, recall_at_k,
                    reciprocal_rank, region_correct, latency_ms)
                 VALUES (%s, %s, %s, %s, %s, %s, %s)
            ON CONFLICT (run_id, question_id) DO NOTHING
            """,
            (run_id, result.question_id, retrieved, result.recall_at_k,
             result.reciprocal_rank, result.region_correct, result.latency_ms),
        )

    db.execute("UPDATE eval_run SET finished_at = now() WHERE run_id = %s", (run_id,))
    log.info("variant %s evaluated over %s questions (run %s)",
             variant, len(questions), run_id)
    return run_id


def run_ablation(k: int = 5, limit: int | None = None,
                 variants: list[str] | None = None) -> dict[str, int]:
    """Run every variant over the same questions. This is the results table."""
    chosen = variants or list(retrieval.VARIANTS)
    return {
        variant: run_variant(variant, k=k, limit=limit,
                             notes=retrieval.VARIANTS[variant].description)
        for variant in chosen
    }


# ---------------------------------------------------------------- reporting

def summarise(run_id: int) -> dict:
    row = db.query(
        """
        SELECT r.variant,
               count(*) AS questions,
               avg(e.recall_at_k)      AS recall_at_k,
               avg(e.reciprocal_rank)  AS mrr,
               avg(CASE WHEN e.region_correct IS TRUE  THEN 1.0
                        WHEN e.region_correct IS FALSE THEN 0.0 END) AS region_correct,
               count(*) FILTER (WHERE e.region_correct IS NOT NULL) AS region_scored,
               avg(e.latency_ms)       AS mean_latency_ms,
               max(e.latency_ms)       AS max_latency_ms
          FROM eval_result e
          JOIN eval_run r ON r.run_id = e.run_id
         WHERE e.run_id = %s
         GROUP BY r.variant
        """,
        (run_id,),
    )
    if not row:
        return {}
    record = row[0]
    percentiles = [
        int(r["latency_ms"]) for r in db.query(
            "SELECT latency_ms FROM eval_result WHERE run_id = %s", (run_id,))
    ]
    return {
        "run_id": run_id,
        "variant": record["variant"],
        "questions": int(record["questions"]),
        "recall_at_k": float(record["recall_at_k"] or 0),
        "mrr": float(record["mrr"] or 0),
        "region_correct": None if record["region_correct"] is None
                          else float(record["region_correct"]),
        "region_scored": int(record["region_scored"]),
        "mean_latency_ms": float(record["mean_latency_ms"] or 0),
        "p95_latency_ms": (
            statistics.quantiles(percentiles, n=20)[18] if len(percentiles) >= 20
            else max(percentiles, default=0)
        ),
    }


def report(run_ids: dict[str, int], k: int = 5) -> str:
    """A markdown table, ready to paste into the report."""
    summaries = [summarise(run_id) for run_id in run_ids.values()]
    summaries = [s for s in summaries if s]
    summaries.sort(key=lambda s: s["mrr"], reverse=True)

    lines = [
        f"| Variant | Questions | Recall@{k} | MRR | Region correct | Mean ms | p95 ms |",
        "|---|---:|---:|---:|---:|---:|---:|",
    ]
    for s in summaries:
        region = "—" if s["region_correct"] is None else f"{s['region_correct']:.1%}"
        lines.append(
            f"| `{s['variant']}` | {s['questions']} | {s['recall_at_k']:.3f} | "
            f"{s['mrr']:.3f} | {region} | {s['mean_latency_ms']:.0f} | "
            f"{s['p95_latency_ms']:.0f} |"
        )

    baseline = next((s for s in summaries if s["variant"] == "vector_only_unfiltered"), None)
    best = next((s for s in summaries if s["variant"] == "hybrid_filtered"), None)
    if baseline and best and baseline["mrr"] > 0:
        delta = (best["mrr"] - baseline["mrr"]) / baseline["mrr"]
        lines += [
            "",
            f"`hybrid_filtered` improves MRR by **{delta:+.1%}** over the naive "
            f"`vector_only_unfiltered` baseline.",
        ]
        if baseline["region_correct"] is not None and best["region_correct"] is not None:
            lines.append(
                f"Region correctness goes from {baseline['region_correct']:.1%} to "
                f"{best['region_correct']:.1%} — the filter's whole purpose."
            )
    return "\n".join(lines)
