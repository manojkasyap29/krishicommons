"""The AI service.

A separate process from the Spring Boot API, for one honest reason: the machine
learning ecosystem is Python and the transactional API is Java, and bridging that
inside one process costs more than an HTTP hop between two. Spring Boot stays the
system of record and the only thing the browser talks to; this service answers
questions and nothing else.

It imports the pipeline package rather than reimplementing retrieval, so the common
key has exactly one definition — the alternative is two subtly different notions of
"which zone is this", which is the bug this whole design exists to avoid.

    uvicorn ai_service.main:app --reload --port 8100
"""

from __future__ import annotations

import logging
import sys
import time
from datetime import date
from pathlib import Path

from fastapi import FastAPI, HTTPException
from pydantic import BaseModel, Field, field_validator

# The pipeline package is a sibling directory, not an installed distribution.
sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "pipeline"))

from krishi_pipeline import db, generate, keys, retrieval  # noqa: E402

logging.basicConfig(level=logging.INFO,
                    format="%(asctime)s %(levelname)-7s %(name)s: %(message)s")
log = logging.getLogger("ai_service")

app = FastAPI(
    title="Krishi Commons AI service",
    version="0.1.0",
    description="Region-and-season filtered retrieval over the Krishi Commons "
                "knowledge base, with grounded answer generation.",
)


# ------------------------------------------------------------------ schemas

class BlankTolerantModel(BaseModel):
    """Treats an empty string as an absent value.

    A form field the asker cleared arrives as "", and to a validator that is a value
    rather than an omission: for a date it is a parse failure, so a question that
    simply did not state a sowing date came back as an error instead of an answer.

    Every field here is optional on purpose — the system is built to answer with
    whatever the asker could tell it and to say what it assumed about the rest. An
    empty box should narrow the answer, never refuse it.
    """

    @field_validator("*", mode="before")
    @classmethod
    def _blank_to_none(cls, value):
        if isinstance(value, str) and not value.strip():
            return None
        return value


class AskRequest(BlankTolerantModel):
    question: str = Field(min_length=3, max_length=2000)
    state: str | None = None
    district: str | None = None
    crop: str | None = Field(default=None, description="Local or English crop name")
    sown_on: date | None = Field(
        default=None,
        description="Sowing date. Beats the calendar date for working out crop stage.",
    )
    language: str | None = Field(default=None, description="ISO code, e.g. kn, ml, hi")
    variant: str = Field(default="hybrid_filtered")
    limit: int = Field(default=6, ge=1, le=20)
    generate_answer: bool = True


class ResolveRequest(BlankTolerantModel):
    crop: str | None = None
    state: str | None = None
    district: str | None = None
    sown_on: date | None = None
    on_date: date | None = None


# ------------------------------------------------------------------- routes

@app.get("/health")
def health() -> dict:
    """Readiness, including whether the corpus is actually usable.

    A service that is up but has no embedded chunks answers every question with
    nothing, which looks like a retrieval bug rather than an empty database — so the
    counts are part of the health check.
    """
    try:
        chunks = db.scalar("SELECT count(*) FROM kb_chunk") or 0
        embedded = db.scalar(
            "SELECT count(*) FROM kb_chunk WHERE embedding IS NOT NULL") or 0
        documents = db.scalar("SELECT count(*) FROM kb_document") or 0
    except Exception as exc:
        raise HTTPException(503, f"database unavailable: {exc}") from exc

    return {
        "status": "ok" if embedded else "degraded",
        "documents": documents,
        "chunks": chunks,
        "embedded_chunks": embedded,
        "variants": sorted(retrieval.VARIANTS),
        "detail": None if embedded else
                  "No embedded chunks. Run: python -m krishi_pipeline.cli run-all --sample",
    }


@app.get("/variants")
def variants() -> list[dict]:
    """The retrieval configurations, for the ablation table in the results."""
    return [
        {
            "name": v.name,
            "description": v.description,
            "uses_vector": v.use_vector,
            "uses_keyword": v.use_keyword,
            "uses_context_filter": v.use_context_filter,
            "uses_boosts": v.use_boosts,
        }
        for v in retrieval.VARIANTS.values()
    ]


@app.post("/resolve")
def resolve(request: ResolveRequest) -> dict:
    """Expose the common key on its own.

    Useful for debugging and, more importantly, for showing a farmer what the system
    thinks it knows about them before it answers.
    """
    key = keys.resolve(
        crop_text=request.crop, state=request.state, district=request.district,
        when=request.on_date or date.today(), sown_on=request.sown_on,
    )
    return {"key": key.as_dict(), "specificity": key.specificity}


@app.post("/ask")
def ask(request: AskRequest) -> dict:
    """Retrieve, then answer.

    Latency is reported because it is one of the numbers the evaluation reports, and
    because a 20-second answer is a different product from a 2-second one regardless
    of how good it is.
    """
    if request.variant not in retrieval.VARIANTS:
        raise HTTPException(
            400, f"Unknown variant {request.variant!r}. "
                 f"Available: {sorted(retrieval.VARIANTS)}")

    started = time.perf_counter()
    context = retrieval.AskerContext(
        state=request.state, district=request.district, crop_text=request.crop,
        sown_on=request.sown_on, language=request.language,
    )

    try:
        hits, key = retrieval.search(
            request.question, context, variant=request.variant, limit=request.limit)
    except Exception as exc:
        log.exception("retrieval failed")
        raise HTTPException(500, f"retrieval failed: {exc}") from exc

    retrieval_ms = int((time.perf_counter() - started) * 1000)

    payload: dict = {
        "question": request.question,
        "variant": request.variant,
        "assumed_context": key.as_dict(),
        "context_explanation": retrieval.explain(hits, key),
        "retrieval_ms": retrieval_ms,
        "hits": [
            {
                "chunk_id": h.chunk_id,
                "doc_id": h.doc_id,
                "title": h.title,
                "content": h.content,
                "origin_type": h.origin_type,
                "origin_id": h.origin_id,
                "source_name": h.source_name,
                "source_url": h.source_url,
                "evidence_level": h.evidence_level,
                "language": h.language,
                "score": round(h.score, 6),
                "vector_rank": h.vector_rank,
                "keyword_rank": h.keyword_rank,
                "context_specificity": h.context_specificity,
            }
            for h in hits
        ],
    }

    if request.generate_answer:
        generated = generate.answer(request.question, hits)
        payload |= generated.as_dict()
        payload["cites_a_source"] = generate.check_faithfulness(generated.text, hits)

    payload["total_ms"] = int((time.perf_counter() - started) * 1000)
    return payload
