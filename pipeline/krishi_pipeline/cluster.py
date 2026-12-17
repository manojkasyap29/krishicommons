"""Gap detection by clustering unanswered questions.

The platform already has a gaps board, and it is honest but manual: it lists
unanswered questions oldest-first and leaves a human to notice that fifteen of them
are the same question. This closes that loop — embed every unanswered question,
cluster the embeddings, and surface clusters that no knowledge card covers.

A cluster of twenty questions with no card is a far stronger signal than twenty
separate rows on a list: it says what to write next, with the evidence for why.

Deliberately plain agglomerative clustering on cosine distance, implemented here
rather than pulled from scikit-learn. The corpus is thousands of questions, not
millions, so an O(n²) distance matrix is fine, and avoiding a heavy dependency keeps
the pipeline installable. If it ever stops being fine, HDBSCAN is the replacement.
"""

from __future__ import annotations

import logging
from dataclasses import dataclass, field

from . import db, embed

log = logging.getLogger(__name__)


@dataclass
class Cluster:
    members: list[int] = field(default_factory=list)
    questions: list[str] = field(default_factory=list)
    centroid: list[float] = field(default_factory=list)
    covered_by: int | None = None

    @property
    def size(self) -> int:
        return len(self.members)


def _cosine(a: list[float], b: list[float]) -> float:
    dot = sum(x * y for x, y in zip(a, b))
    na = sum(x * x for x in a) ** 0.5
    nb = sum(y * y for y in b) ** 0.5
    return 0.0 if na == 0 or nb == 0 else dot / (na * nb)


def _centroid(vectors: list[list[float]]) -> list[float]:
    if not vectors:
        return []
    width = len(vectors[0])
    return [sum(v[i] for v in vectors) / len(vectors) for i in range(width)]


def unanswered_questions(limit: int = 500) -> list[dict]:
    """Questions with no accepted answer, from both the platform and the KCC data.

    A post counts as unanswered when it is a question with no comments; a KCC row
    counts when the officer's reply is missing or too short to be guidance.
    """
    posts = db.query(
        """
        SELECT p.id AS ref, p.title AS question, 'post' AS kind
          FROM posts p
         WHERE p.type = 'question'
           AND p.status = 'published'
           AND NOT EXISTS (SELECT 1 FROM comments c WHERE c.post_id = p.id)
         ORDER BY p.created_at
         LIMIT %s
        """,
        (limit,),
    )
    kcc = db.query(
        """
        SELECT q.source_row_id AS ref, q.question, 'kcc' AS kind
          FROM cln_kcc_query q
         WHERE q.answer IS NULL OR length(btrim(q.answer)) < 40
         ORDER BY q.asked_on NULLS LAST
         LIMIT %s
        """,
        (limit,),
    )
    return posts + kcc


def cluster_questions(threshold: float = 0.72, limit: int = 500) -> list[Cluster]:
    """Group near-duplicate questions.

    ``threshold`` is cosine similarity to a cluster's current centroid. 0.72 is set
    from inspection, not tuned against a metric — there is no labelled clustering
    ground truth here, and pretending otherwise would be dishonest. Raise it for
    tighter, more literal groups.
    """
    rows = unanswered_questions(limit=limit)
    if not rows:
        log.info("no unanswered questions to cluster")
        return []

    model = embed.get_model()
    vectors = list(model.embed([r["question"] for r in rows]))

    clusters: list[Cluster] = []
    for index, vector in enumerate(vectors):
        vector = list(vector)
        best, best_score = None, 0.0
        for cluster in clusters:
            score = _cosine(vector, cluster.centroid)
            if score > best_score:
                best, best_score = cluster, score

        if best is not None and best_score >= threshold:
            best.members.append(index)
            best.questions.append(rows[index]["question"])
            best.centroid = _centroid(
                [list(vectors[i]) for i in best.members])
        else:
            clusters.append(Cluster(members=[index],
                                    questions=[rows[index]["question"]],
                                    centroid=vector))

    clusters.sort(key=lambda c: c.size, reverse=True)
    log.info("clustered %s questions into %s groups", len(rows), len(clusters))
    return clusters


def covered_by_a_card(question: str, min_score: float = 0.0) -> int | None:
    """Is there already a published knowledge card for this question?

    Uses the real retrieval path rather than a separate similarity query, so "covered"
    here means the same thing it means to a farmer asking the question.
    """
    from . import retrieval

    hits, _ = retrieval.search(question, variant="hybrid_unfiltered", limit=3)
    for hit in hits:
        if hit.origin_type == "knowledge_card" and hit.score > min_score:
            return hit.doc_id
    return None


def gap_report(threshold: float = 0.72, limit: int = 500,
               min_cluster_size: int = 2) -> list[dict]:
    """Clusters with no knowledge card behind them: the writing queue."""
    report = []
    for cluster in cluster_questions(threshold=threshold, limit=limit):
        if cluster.size < min_cluster_size:
            continue
        covered = covered_by_a_card(cluster.questions[0])
        report.append({
            "size": cluster.size,
            "representative": cluster.questions[0],
            "examples": cluster.questions[1:4],
            "covered_by_card": covered,
            "priority": cluster.size if covered is None else 0,
        })
    report.sort(key=lambda r: r["priority"], reverse=True)
    return report
