"""Build the serving layer: kb_document, kb_chunk, kb_document_context.

Four things become retrievable, and they are deliberately kept in one table so
retrieval does not have to know the difference:

    knowledge_card   the platform's own distilled, cited, reviewed guidance
    kcc_answer       a Kisan Call Centre question and the officer's reply
    oral_account     a transcribed recording from the oral archive
    advisory         a page of an institutional package of practice

What does *not* collapse is provenance. ``origin_type`` and ``origin_id`` point back
at the real record, and the evidence level comes from the source rather than being
assigned here — a knowledge card keeps the label a scientist gave it, a single KCC
reply is capped at ``expert_reviewed``, and an oral account is ``field_experience``
however compelling it is. An answer can therefore always say what kind of thing it
is standing on.

Rebuilding is idempotent: documents are upserted on (origin_type, origin_id,
language) and chunks are only rewritten when their content hash changes, so a nightly
rebuild re-embeds only what actually moved.
"""

from __future__ import annotations

import logging
from collections.abc import Iterator

from . import db
from .config import settings
from .runner import Batch

log = logging.getLogger(__name__)

SOURCE_KEY = "serving"


# ----------------------------------------------------------------- chunking

def chunk_text(text: str, size: int | None = None, overlap: int | None = None
               ) -> Iterator[str]:
    """Split on paragraph boundaries, packing up to ``size`` characters.

    Paragraph-first rather than fixed-width: a single agronomic instruction ("spray
    at 2 ml per litre, 20 days after sowing") losing its dosage to a chunk boundary
    is a wrong answer, not a slightly worse one. The overlap exists to catch the
    cases where a paragraph break falls mid-instruction anyway.
    """
    config = settings()
    size = size or config.chunk_chars
    overlap = overlap or config.chunk_overlap

    cleaned = (text or "").strip()
    if not cleaned:
        return
    if len(cleaned) <= size:
        yield cleaned
        return

    paragraphs = [p.strip() for p in cleaned.split("\n\n") if p.strip()]
    if not paragraphs:
        paragraphs = [cleaned]

    buffer = ""
    for paragraph in paragraphs:
        if len(buffer) + len(paragraph) + 2 <= size:
            buffer = f"{buffer}\n\n{paragraph}" if buffer else paragraph
            continue
        if buffer:
            yield buffer
            tail = buffer[-overlap:] if overlap else ""
            buffer = f"{tail}\n\n{paragraph}".strip() if tail else paragraph
        else:
            # A single paragraph longer than the window: hard-split it.
            for start in range(0, len(paragraph), size - overlap):
                piece = paragraph[start:start + size]
                if piece.strip():
                    yield piece.strip()
            buffer = ""
    if buffer:
        yield buffer


def _write_document(cur, *, origin_type: str, origin_id: str, title: str,
                    language: str, evidence_level: str, source_name: str | None,
                    source_url: str | None, body: str,
                    contexts: list[tuple[str | None, str | None, str | None, str | None, str]],
                    ) -> int:
    """Upsert one document, replace its context rows, and sync its chunks."""
    cur.execute(
        """
        INSERT INTO kb_document (origin_type, origin_id, title, source_name, source_url,
                                 language, evidence_level, retrieved_at)
             VALUES (%s, %s, %s, %s, %s, %s, %s, now())
        ON CONFLICT (origin_type, origin_id, language) DO UPDATE
                SET title = EXCLUDED.title,
                    source_name = EXCLUDED.source_name,
                    source_url = EXCLUDED.source_url,
                    evidence_level = EXCLUDED.evidence_level,
                    retrieved_at = now()
          RETURNING doc_id
        """,
        (origin_type, origin_id, title[:400], source_name, source_url,
         language, evidence_level),
    )
    doc_id = cur.fetchone()[0]

    cur.execute("DELETE FROM kb_document_context WHERE doc_id = %s", (doc_id,))
    for crop_id, zone_id, season, stage_id, confidence in contexts:
        if not any((crop_id, zone_id, season, stage_id)):
            continue
        cur.execute(
            """
            INSERT INTO kb_document_context
                   (doc_id, crop_id, zone_id, season, stage_id, confidence)
                 VALUES (%s, %s, %s, %s, %s, %s)
            """,
            (doc_id, crop_id, zone_id, season, stage_id, confidence),
        )

    pieces = list(chunk_text(body))
    for index, piece in enumerate(pieces):
        cur.execute(
            """
            INSERT INTO kb_chunk (doc_id, chunk_index, content, content_hash, token_count)
                 VALUES (%s, %s, %s, md5(%s), %s)
            ON CONFLICT (doc_id, chunk_index) DO UPDATE
                    SET content = EXCLUDED.content,
                        content_hash = EXCLUDED.content_hash,
                        token_count = EXCLUDED.token_count,
                        -- Content changed, so the old vector is stale. Null it and let
                        -- the embedding step pick it up, rather than serving a vector
                        -- that no longer describes the text.
                        embedding = NULL,
                        embedded_at = NULL
                  WHERE kb_chunk.content_hash IS DISTINCT FROM md5(EXCLUDED.content)
            """,
            (doc_id, index, piece, piece, max(1, len(piece) // 4)),
        )
    # Drop chunks left over from a longer previous version.
    cur.execute(
        "DELETE FROM kb_chunk WHERE doc_id = %s AND chunk_index >= %s",
        (doc_id, len(pieces)),
    )
    return doc_id


# --------------------------------------------------------- knowledge cards

def build_knowledge_cards(batch: Batch) -> int:
    """Published knowledge cards become documents.

    Only published ones: a draft or under-review card is exactly the kind of
    unreviewed guidance the export rules already refuse to let out, and retrieval
    is a louder channel than export.
    """
    from . import keys

    cards = db.query(
        """
        SELECT c.id, c.title, c.summary, c.body, c.evidence_level,
               c.applicable_states, c.applicable_districts, c.climate_note, c.season,
               p.display_name AS author
          FROM knowledge_cards c
          LEFT JOIN profiles p ON p.id = c.created_by
         WHERE c.status = 'published'
        """
    )

    written = 0
    with db.connect() as conn, conn.cursor() as cur:
        for card in cards:
            body_parts = [card["summary"] or "", card["body"] or ""]
            if card["climate_note"]:
                body_parts.append(f"Applies where: {card['climate_note']}")
            body = "\n\n".join(p for p in body_parts if p.strip())

            # Applicability comes from the card's own tags, not from parsing its
            # title. The platform already makes contributors tag crop and location
            # explicitly, and a stated tag is worth far more than a regex: resolving
            # "Upward leaf curl in transplanted tomato" from the title missed the crop
            # entirely, which left the card matching every regional filter.
            tags = db.query(
                """
                SELECT t.slug, t.name, t.category
                  FROM knowledge_card_tags kct
                  JOIN tags t ON t.id = kct.tag_id
                 WHERE kct.card_id = %s
                """,
                (card["id"],),
            )
            crop_ids = [
                resolved for resolved in (
                    keys.resolve_crop(tag["slug"]) or keys.resolve_crop(tag["name"])
                    for tag in tags
                    if tag["category"] in ("crop", "livestock", "fishery")
                ) if resolved
            ]

            districts = [d.strip() for d in (card["applicable_districts"] or "").split(",")
                         if d.strip()]
            states = [s.strip() for s in (card["applicable_states"] or "").split(",")
                      if s.strip()]
            # Location tags are a second source for the zone, and often the only one.
            location_tags = [tag["name"] for tag in tags if tag["category"] == "location"]

            zone_ids = []
            for district in districts:
                zone = keys.resolve_zone(states[0] if states else None, district)
                if zone:
                    zone_ids.append(zone)
            if not zone_ids:
                for place in location_tags:
                    zone = keys.resolve_zone(states[0] if states else None, place)
                    if zone:
                        zone_ids.append(zone)

            season = keys.normalise_season(card["season"])
            # One row per (crop, zone) pair: a card about tomato in Kolar should match a
            # tomato question from Kolar on both axes, not on whichever was listed first.
            contexts = [
                (crop_id, zone_id, season, None, "stated")
                for crop_id in (crop_ids or [None])
                for zone_id in (dict.fromkeys(zone_ids) or [None])
            ]

            _write_document(
                cur,
                origin_type="knowledge_card", origin_id=card["id"],
                title=card["title"], language="en",
                evidence_level=card["evidence_level"],
                source_name=card["author"], source_url=f"/knowledge/{card['id']}",
                body=body, contexts=contexts,
            )
            written += 1
        conn.commit()

    log.info("serving: %s knowledge cards", written)
    return written


# ------------------------------------------------------------ kcc answers

def build_kcc_answers(batch: Batch, limit: int | None = None) -> int:
    """Answered KCC queries become documents.

    Unanswered ones are skipped — a question with no reply is a knowledge gap, not
    knowledge, and it is already surfaced as one on the gaps board.
    """
    rows = db.query(
        """
        SELECT id, source_row_id, question, answer, crop_id, zone_id, season,
               state, district, asked_on
          FROM cln_kcc_query
         WHERE answer IS NOT NULL AND btrim(answer) <> ''
           AND length(answer) >= 40
         ORDER BY asked_on DESC NULLS LAST
         LIMIT %s
        """,
        (limit or 100000,),
    )

    written = 0
    with db.connect() as conn, conn.cursor() as cur:
        for row in rows:
            body = f"Question: {row['question']}\n\nAnswer: {row['answer']}"
            title = row["question"][:200]
            place = ", ".join(p for p in (row["district"], row["state"]) if p)
            _write_document(
                cur,
                origin_type="kcc_answer", origin_id=row["source_row_id"],
                title=title, language="en",
                # One officer's reply under time pressure. Useful, attributable,
                # and explicitly not research.
                evidence_level="expert_reviewed",
                source_name=f"Kisan Call Centre{f' — {place}' if place else ''}",
                source_url=None, body=body,
                contexts=[(row["crop_id"], row["zone_id"], row["season"], None, "stated")],
            )
            written += 1
        conn.commit()

    log.info("serving: %s KCC answers", written)
    return written


# ----------------------------------------------------------- oral accounts

def build_oral_accounts(batch: Batch) -> int:
    """Published oral accounts become documents, credited to the speaker.

    The transcript is what gets indexed — audio cannot be searched, which is why the
    platform refuses to publish an account without one. The speaker is named as the
    source because the knowledge is theirs; whoever held the phone is not the author.
    """
    from . import keys

    rows = db.query(
        """
        SELECT id, title, summary, transcript, translation, language,
               speaker_name, state, district
          FROM oral_records
         WHERE status = 'published'
           AND transcript IS NOT NULL AND btrim(transcript) <> ''
        """
    )

    written = 0
    with db.connect() as conn, conn.cursor() as cur:
        for row in rows:
            crop_id = keys.resolve_crop(row["title"])
            zone_id = keys.resolve_zone(row["state"], row["district"])
            contexts = [(crop_id, zone_id, None, None, "stated")]

            # The spoken language, indexed as spoken.
            body = "\n\n".join(p for p in (row["summary"], row["transcript"]) if p)
            _write_document(
                cur,
                origin_type="oral_account", origin_id=row["id"],
                title=row["title"], language=row["language"] or "en",
                evidence_level="field_experience",
                source_name=row["speaker_name"],
                source_url=f"/oral/{row['id']}", body=body, contexts=contexts,
            )
            written += 1

            # And the English translation as its own document, so an English query
            # can reach it without relying on cross-lingual embedding alone.
            if row["translation"] and row["translation"].strip():
                _write_document(
                    cur,
                    origin_type="oral_account", origin_id=row["id"],
                    title=row["title"], language="en",
                    evidence_level="field_experience",
                    source_name=row["speaker_name"],
                    source_url=f"/oral/{row['id']}",
                    body=row["translation"], contexts=contexts,
                )
                written += 1
        conn.commit()

    log.info("serving: %s oral account documents", written)
    return written


def rebuild_all(batch: Batch, kcc_limit: int | None = None) -> dict[str, int]:
    counts = {
        "knowledge_cards": build_knowledge_cards(batch),
        "kcc_answers": build_kcc_answers(batch, limit=kcc_limit),
        "oral_accounts": build_oral_accounts(batch),
    }
    batch.rows_written += sum(counts.values())
    return counts
