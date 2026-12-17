"""Filtered hybrid retrieval — the core of this project.

Ordinary RAG embeds the question, takes the nearest chunks, and generates. That is
what everyone builds, and on this corpus it is actively dangerous: "what do I spray
for whitefly" has an excellent nearest neighbour written for a different crop in a
different climate in a different month, and the model will present it with total
confidence.

So retrieval here happens in a fixed order:

    1. RESOLVE   the asker's own context — crop, agro-climatic zone, season, stage
    2. FILTER    to documents valid for that context (or explicitly unrestricted)
    3. RANK      inside that set, fusing vector similarity with keyword search
    4. BOOST     by how specifically a document states where it applies, and by the
                 strength of its evidence label

Step 2 is the contribution. Steps 3 and 4 are good practice.

Every variant is selectable by name so the evaluation harness can run ablations
without touching this code — ``VARIANTS`` is the list of configurations compared in
the results chapter, which is also why the filter is a flag rather than an
assumption.
"""

from __future__ import annotations

import logging
from dataclasses import dataclass, field
from datetime import date
from typing import Any

from . import db, embed, keys

log = logging.getLogger(__name__)


# --------------------------------------------------------------------- config

@dataclass(frozen=True)
class Variant:
    """A retrieval configuration. Named, so results can refer to it."""

    name: str
    use_vector: bool = True
    use_keyword: bool = True
    use_context_filter: bool = True
    use_boosts: bool = True
    description: str = ""


VARIANTS: dict[str, Variant] = {
    "hybrid_filtered": Variant(
        "hybrid_filtered",
        description="The full system: context filter, hybrid fusion, boosts.",
    ),
    "hybrid_unfiltered": Variant(
        "hybrid_unfiltered", use_context_filter=False,
        description="Ablation: same ranking, no regional filter. Isolates what the "
                    "common key is worth.",
    ),
    "vector_only": Variant(
        "vector_only", use_keyword=False,
        description="Ablation: embeddings alone. Shows what keyword search adds for "
                    "local terms that embeddings handle badly.",
    ),
    "keyword_only": Variant(
        "keyword_only", use_vector=False,
        description="Ablation: lexical baseline.",
    ),
    "vector_only_unfiltered": Variant(
        "vector_only_unfiltered", use_keyword=False, use_context_filter=False,
        use_boosts=False,
        description="The naive baseline almost every RAG tutorial builds.",
    ),
}

# Reciprocal Rank Fusion constant. 60 is the value from the original paper and is
# deliberately not tuned here: tuning it on the same questions used for evaluation
# would make the reported numbers meaningless.
RRF_K = 60

# How much a document's own evidence label is worth in the final ordering. These are
# a stated editorial position, not a learned weight: a field report is genuinely
# useful and genuinely weaker than a package of practice, and the ranking should say
# so even when the field report is a slightly better textual match.
EVIDENCE_WEIGHT = {
    "research_backed": 1.00,
    "expert_reviewed": 0.85,
    "community_confirmed": 0.70,
    "field_experience": 0.55,
}


@dataclass
class AskerContext:
    """Who is asking, and from where. Everything is optional."""

    state: str | None = None
    district: str | None = None
    crop_text: str | None = None
    sown_on: date | None = None
    on_date: date | None = None
    language: str | None = None

    def resolve(self) -> keys.ContextKey:
        return keys.resolve(
            crop_text=self.crop_text,
            state=self.state,
            district=self.district,
            when=self.on_date or date.today(),
            sown_on=self.sown_on,
        )


@dataclass
class Hit:
    chunk_id: int
    doc_id: int
    content: str
    title: str
    origin_type: str
    origin_id: str
    source_name: str | None
    source_url: str | None
    evidence_level: str
    language: str
    score: float
    vector_rank: int | None = None
    keyword_rank: int | None = None
    context_specificity: int = 0
    matched_context: dict[str, Any] = field(default_factory=dict)

    @property
    def citation(self) -> str:
        who = self.source_name or "Krishi Commons"
        return f"{self.title} — {who}"


# ------------------------------------------------------------------- the query

# A document is a candidate when, on every *hard* axis the asker has a value for, the
# document either states the same value or states nothing. "States nothing" is a
# legitimate match (national guidance) but scores lower via context_specificity, so a
# card written for this exact zone outranks a generic one.
#
# Only crop and zone are hard filters, and that distinction was earned the hard way.
# Filtering on season as well looked right and was wrong: season is a property of the
# *question*, not of the asker. A farmer in December asking why her kharif ragi went
# yellow is asking about July, and hard-filtering to the current season silently
# dropped the one Kisan Call Centre answer that addressed her question exactly. Crop
# and place are facts about the asker that cannot be stale; season and crop stage are
# guesses about intent, so they boost rather than exclude.
_CONTEXT_PREDICATE = """
    EXISTS (
        SELECT 1
          FROM kb_document_context x
         WHERE x.doc_id = d.doc_id
           AND (%(crop_id)s::text IS NULL OR x.crop_id IS NULL OR x.crop_id = %(crop_id)s)
           AND (%(zone_id)s::text IS NULL OR x.zone_id IS NULL OR x.zone_id = %(zone_id)s)
    )
    OR NOT EXISTS (SELECT 1 FROM kb_document_context x2 WHERE x2.doc_id = d.doc_id)
"""

_SPECIFICITY = """
    COALESCE((
        SELECT max(
                 (x.crop_id IS NOT NULL)::int
               + (x.zone_id IS NOT NULL)::int
               + (x.season  IS NOT NULL)::int
               + (x.stage_id IS NOT NULL)::int
               + CASE WHEN x.crop_id = %(crop_id)s THEN 2 ELSE 0 END
               + CASE WHEN x.zone_id = %(zone_id)s THEN 2 ELSE 0 END
               + CASE WHEN x.season  = %(season)s  THEN 1 ELSE 0 END
             )
          FROM kb_document_context x WHERE x.doc_id = d.doc_id
    ), 0)
"""


def search(
    question: str,
    context: AskerContext | None = None,
    variant: str = "hybrid_filtered",
    limit: int = 8,
    candidate_pool: int = 60,
) -> tuple[list[Hit], keys.ContextKey]:
    """Retrieve chunks for a question. Returns the hits and the resolved key.

    The resolved key is returned alongside so the caller can show the farmer what the
    system assumed about them — "answered for finger millet, eastern dry zone,
    kharif" — which is the difference between an answer they can sanity-check and one
    they have to take on trust.
    """
    config = VARIANTS[variant]
    context = context or AskerContext()
    key = context.resolve() if config.use_context_filter else keys.ContextKey()

    params: dict[str, Any] = {
        "crop_id": key.crop_id,
        "zone_id": key.zone_id,
        "season": key.season,
        "question": question,
        "pool": candidate_pool,
        "limit": limit,
        "language": context.language,
    }

    where_context = f"AND ({_CONTEXT_PREDICATE})" if config.use_context_filter else ""

    # Vector side: cosine distance, nearest first.
    vector_cte = "SELECT NULL::bigint AS chunk_id, NULL::int AS rank WHERE false"
    if config.use_vector:
        params["embedding"] = "[" + ",".join(
            f"{v:.6f}" for v in embed.embed_query(question)
        ) + "]"
        vector_cte = f"""
            SELECT c.chunk_id,
                   row_number() OVER (ORDER BY c.embedding <=> %(embedding)s::vector) AS rank
              FROM kb_chunk c
              JOIN kb_document d ON d.doc_id = c.doc_id
             WHERE c.embedding IS NOT NULL
               AND d.superseded_by IS NULL
               {where_context}
             ORDER BY c.embedding <=> %(embedding)s::vector
             LIMIT %(pool)s
        """

    # Keyword side: 'simple' configuration, matching the generated tsvector — English
    # stemming would damage transliterated Indic words, which are exactly the terms a
    # farmer is most likely to type.
    keyword_cte = "SELECT NULL::bigint AS chunk_id, NULL::int AS rank WHERE false"
    if config.use_keyword:
        keyword_cte = f"""
            SELECT c.chunk_id,
                   row_number() OVER (
                       ORDER BY ts_rank(c.content_tsv,
                                        websearch_to_tsquery('simple', %(question)s)) DESC
                   ) AS rank
              FROM kb_chunk c
              JOIN kb_document d ON d.doc_id = c.doc_id
             WHERE c.content_tsv @@ websearch_to_tsquery('simple', %(question)s)
               AND d.superseded_by IS NULL
               {where_context}
             LIMIT %(pool)s
        """

    boost_sql = "1.0"
    if config.use_boosts:
        # Specificity is capped so a very precisely-scoped document cannot outrank a
        # far better textual match on scope alone.
        boost_sql = (
            f"(1.0 + 0.04 * LEAST({_SPECIFICITY}, 8)) "
            f"* COALESCE(%(w_research)s, 1.0)"
        )

    sql = f"""
        WITH vector_hits AS ({vector_cte}),
             keyword_hits AS ({keyword_cte}),
             fused AS (
                 SELECT COALESCE(v.chunk_id, k.chunk_id) AS chunk_id,
                        v.rank AS vector_rank,
                        k.rank AS keyword_rank,
                        COALESCE(1.0 / ({RRF_K} + v.rank), 0)
                      + COALESCE(1.0 / ({RRF_K} + k.rank), 0) AS rrf
                   FROM vector_hits v
                   FULL OUTER JOIN keyword_hits k ON k.chunk_id = v.chunk_id
             )
        SELECT DISTINCT ON (d.origin_type, d.origin_id)
               c.chunk_id, c.doc_id, c.content,
               d.title, d.origin_type, d.origin_id, d.source_name, d.source_url,
               d.evidence_level, d.language,
               f.vector_rank, f.keyword_rank,
               f.rrf,
               {_SPECIFICITY} AS context_specificity,
               f.rrf * {boost_sql} AS score
          FROM fused f
          JOIN kb_chunk c    ON c.chunk_id = f.chunk_id
          JOIN kb_document d ON d.doc_id   = c.doc_id
         ORDER BY d.origin_type, d.origin_id,
                  -- One source, one hit. An oral account stored as both a Kannada
                  -- transcript and an English translation is the same testimony, not
                  -- two; returning both would double-count it in recall@k and waste a
                  -- slot in the answer. Prefer the asker's language, then English.
                  (d.language = COALESCE(%(language)s, 'en')) DESC,
                  (d.language = 'en') DESC,
                  score DESC
    """

    # DISTINCT ON forces an ordering by doc_id, so the real ordering and the limit are
    # applied in an outer query.
    sql = f"""
        SELECT * FROM ({sql}) ranked
         ORDER BY score DESC
         LIMIT %(limit)s
    """

    # The evidence weight is applied per row, so it is passed as a CASE rather than a
    # scalar. Building it here keeps the SQL above readable.
    if config.use_boosts:
        case = " ".join(
            f"WHEN '{level}' THEN {weight}" for level, weight in EVIDENCE_WEIGHT.items()
        )
        sql = sql.replace("COALESCE(%(w_research)s, 1.0)",
                          f"(CASE d.evidence_level {case} ELSE 0.5 END)")

    rows = db.query(sql, params)

    hits = [
        Hit(
            chunk_id=r["chunk_id"], doc_id=r["doc_id"], content=r["content"],
            title=r["title"], origin_type=r["origin_type"], origin_id=r["origin_id"],
            source_name=r["source_name"], source_url=r["source_url"],
            evidence_level=r["evidence_level"], language=r["language"],
            score=float(r["score"]), vector_rank=r["vector_rank"],
            keyword_rank=r["keyword_rank"],
            context_specificity=int(r["context_specificity"] or 0),
        )
        for r in rows
    ]
    log.info("variant=%s question=%r key=%s hits=%s",
             variant, question[:60], key.as_dict(), len(hits))
    return hits, key


def explain(hits: list[Hit], key: keys.ContextKey) -> str:
    """A plain-language note on what the system assumed and what it found.

    Shown to the farmer, not kept for developers: an answer whose assumptions are
    invisible cannot be corrected by the person best placed to correct it.
    """
    assumed = [f"{name} {value}" for name, value in
               (("crop", key.crop_id), ("zone", key.zone_id),
                ("season", key.season), ("stage", key.stage_id))
               if value]
    head = ("Answered for " + ", ".join(assumed)) if assumed else \
           "Answered without a region or crop, so this is general guidance"
    return f"{head}. {len(hits)} source(s) considered."
