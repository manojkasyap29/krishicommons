"""AI-assisted distillation: draft a knowledge card, for a human to approve.

This is the highest-leverage piece of AI in the whole project, and the least
glamorous. Distillation — turning a discussion into a cited, scoped, labelled
knowledge card — is the platform's entire value-add, and it requires agronomic
judgement, which means it requires a KVK scientist. There are roughly 730 KVKs for
about 100 million farm households. The expert is the bottleneck, and no amount of
retrieval quality changes that.

So the model does not decide anything. It drafts: it reads the thread, proposes a
title, a summary, an applicability and a suggested evidence level, and a human
either corrects it or throws it away. That turns thirty minutes of expert time into
three, and the approval is still a named person putting their name to it — which is
what the evidence label is supposed to mean.

What the model is explicitly *not* allowed to do:
  - publish anything (the API refuses: only a moderator role can)
  - choose ``research_backed`` (it cannot read the research, so it must not claim it)
  - invent an applicability the thread does not state
"""

from __future__ import annotations

import json
import logging
import os
import textwrap

import requests

from . import db

log = logging.getLogger(__name__)


DRAFT_PROMPT = textwrap.dedent("""
    You are drafting a knowledge card from a discussion on an Indian agricultural
    knowledge platform. A human reviewer will correct or reject your draft — your job
    is to save them typing, not to decide anything.

    Return ONLY a JSON object with these keys:
      title              one line, specific, naming crop and problem
      summary            one paragraph a farmer can act on
      body               markdown; what to do, with quantities exactly as stated
      applicable_states  comma-separated, ONLY states the thread actually mentions
      applicable_districts  comma-separated, ONLY districts the thread mentions
      climate_note       the conditions this applies to, if the thread says
      season             one of kharif, rabi, zaid, perennial, year_round, other
      evidence_level     one of field_experience, community_confirmed, expert_reviewed
      change_note        one line on what you based the draft on
      uncertainties      a list of things the reviewer must check before publishing

    Rules:
    - Use ONLY what the discussion says. Do not add agronomy from general knowledge,
      even if you are confident it is correct. The reviewer needs to see the thread's
      claims, not yours.
    - Never return research_backed. You cannot read the research.
    - If the thread states no region, leave the applicability fields empty rather
      than guessing. An empty applicability is honest; a wrong one is dangerous.
    - Put anything doubtful in uncertainties. A long uncertainties list is a good
      draft, not a bad one.
""").strip()


def thread_text(post_id: str) -> str:
    """The post and its replies, as plain text for the model."""
    post = db.query(
        """
        SELECT p.title, p.body, p.type, p.evidence_level, p.season,
               pr.display_name AS author, pr.state, pr.district
          FROM posts p LEFT JOIN profiles pr ON pr.id = p.author_id
         WHERE p.id = %s
        """,
        (post_id,),
    )
    if not post:
        raise ValueError(f"No such post: {post_id}")
    post = post[0]

    # A post carries its place as tags, not columns — there is no location column on
    # posts by design, since district is the finest location this platform stores and
    # it is expressed through the tag vocabulary.
    place_tags = db.query(
        """
        SELECT t.name, t.category
          FROM post_tags pt JOIN tags t ON t.id = pt.tag_id
         WHERE pt.post_id = %s AND t.category IN ('location', 'crop', 'season')
         ORDER BY t.category, t.name
        """,
        (post_id,),
    )

    comments = db.query(
        """
        SELECT c.body, pr.display_name AS author, c.signal
          FROM comments c LEFT JOIN profiles pr ON pr.id = c.author_id
         WHERE c.post_id = %s
         ORDER BY c.created_at
        """,
        (post_id,),
    )

    parts = [
        f"TITLE: {post['title']}",
        f"TYPE: {post['type']}   EVIDENCE AS POSTED: {post['evidence_level']}",
        "TAGS: " + (", ".join(
            "{}={}".format(tag["category"], tag["name"]) for tag in place_tags) or "-"),
        f"AUTHOR'S OWN DISTRICT: {post['district'] or '-'}, {post['state'] or '-'}   "
        f"SEASON: {post['season'] or '-'}",
        f"AUTHOR: {post['author']}",
        "",
        post["body"] or "",
        "",
        "--- REPLIES ---",
    ]
    for comment in comments:
        signal = f" [{comment['signal']}]" if comment.get("signal") else ""
        parts.append(f"{comment['author']}{signal}: {comment['body']}")
    return "\n".join(parts)


def _call_model(prompt: str) -> str:
    provider = (os.getenv("LLM_PROVIDER") or "none").strip().lower()
    if provider == "none":
        raise RuntimeError(
            "Drafting needs a model. Set LLM_PROVIDER to ollama, openai or anthropic."
        )

    if provider == "ollama":
        response = requests.post(
            f"{os.getenv('OLLAMA_BASE_URL', 'http://localhost:11434').rstrip('/')}/api/generate",
            json={"model": os.getenv("LLM_MODEL", "llama3.1:8b"), "prompt": prompt,
                  "stream": False, "format": "json",
                  "options": {"temperature": 0.1}},
            timeout=300,
        )
        response.raise_for_status()
        return response.json().get("response", "")

    if provider == "openai":
        response = requests.post(
            "https://api.openai.com/v1/chat/completions",
            headers={"Authorization": f"Bearer {os.environ['OPENAI_API_KEY']}"},
            json={"model": os.getenv("LLM_MODEL", "gpt-4o-mini"), "temperature": 0.1,
                  "response_format": {"type": "json_object"},
                  "messages": [{"role": "user", "content": prompt}]},
            timeout=180,
        )
        response.raise_for_status()
        return response.json()["choices"][0]["message"]["content"]

    if provider == "anthropic":
        response = requests.post(
            "https://api.anthropic.com/v1/messages",
            headers={"x-api-key": os.environ["ANTHROPIC_API_KEY"],
                     "anthropic-version": "2023-06-01"},
            json={"model": os.getenv("LLM_MODEL", "claude-sonnet-4-5"),
                  "max_tokens": 2000, "temperature": 0.1,
                  "messages": [{"role": "user", "content": prompt}]},
            timeout=180,
        )
        response.raise_for_status()
        return "".join(b.get("text", "") for b in response.json().get("content", []))

    raise RuntimeError(f"Unknown LLM_PROVIDER: {provider}")


FORBIDDEN_EVIDENCE = {"research_backed"}
ALLOWED_SEASONS = {"kharif", "rabi", "zaid", "perennial", "year_round", "other"}


def draft_card(post_id: str) -> dict:
    """Draft a card from a thread. Returns a suggestion, never a saved record.

    The output is validated before it is returned: a model that ignores the rules and
    claims ``research_backed`` or invents a season gets corrected here rather than
    having its output trusted because it came back as well-formed JSON.
    """
    prompt = f"{DRAFT_PROMPT}\n\nDISCUSSION:\n{thread_text(post_id)}\n\nJSON:"
    raw = _call_model(prompt)

    try:
        draft = json.loads(raw)
    except json.JSONDecodeError:
        start, end = raw.find("{"), raw.rfind("}")
        if start < 0 or end < 0:
            raise RuntimeError(f"Model did not return JSON: {raw[:200]}")
        draft = json.loads(raw[start:end + 1])

    if draft.get("evidence_level") in FORBIDDEN_EVIDENCE:
        draft["evidence_level"] = "community_confirmed"
        draft.setdefault("uncertainties", []).append(
            "Draft claimed research_backed, which a model may not assign; downgraded. "
            "A reviewer must cite the research to restore it."
        )
    if draft.get("season") not in ALLOWED_SEASONS:
        draft["season"] = None

    draft["status"] = "draft"
    draft["drafted_by"] = "ai"
    draft["source_post_id"] = post_id
    draft.setdefault("uncertainties", [])
    draft["uncertainties"].append(
        "Drafted by a model from the thread text. Check every quantity against the "
        "original discussion before publishing."
    )
    return draft
