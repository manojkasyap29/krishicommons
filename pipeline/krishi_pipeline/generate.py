"""Answer generation, grounded in retrieved sources.

Three rules, enforced in the prompt and checkable afterwards:

1. **Only what the sources say.** The model is given numbered sources and told to
   answer from them alone. Anything it cannot support, it must decline to claim.
2. **Every claim carries its source number**, so the answer can be traced back the
   same way a knowledge card can.
3. **Escalate anything urgent.** Pest outbreaks, sick animals and chemicals near
   harvest get a line pointing to the local KVK or veterinary officer, because this
   is community knowledge and not a prescription.

The provider is pluggable, and ``none`` is a first-class option rather than a
failure mode: it returns an extractive answer built from the retrieved passages. That
matters for a demo on a laptop with no API key and no GPU — the retrieval work is
what this project is about, and it should be inspectable without a model in the way.
"""

from __future__ import annotations

import logging
import os
import textwrap
from dataclasses import dataclass, field

import requests

from .retrieval import Hit

log = logging.getLogger(__name__)


SYSTEM_PROMPT = textwrap.dedent("""
    You answer questions from Indian farmers, using only the numbered sources given.

    Rules, without exception:
    - Use ONLY the sources. If they do not answer the question, say plainly that the
      knowledge base does not cover it. Never fill a gap from general knowledge.
    - Cite the source number in square brackets after each claim, like [2].
    - Keep to plain language, short sentences, no jargon. The reader may have had
      little formal schooling and great practical expertise. Do not talk down.
    - State quantities exactly as the source does, with units. Never round a dose or
      a concentration, and never convert one.
    - If the sources disagree, say so and give both, with their evidence labels.
    - For anything urgent — a spreading pest, a sick animal, chemicals close to
      harvest — end by telling them to contact their local KVK or agriculture or
      veterinary officer. This is community knowledge, not a prescription.
    - Answer in the same language as the question.
""").strip()


@dataclass
class Answer:
    text: str
    sources: list[Hit] = field(default_factory=list)
    provider: str = "none"
    model: str | None = None
    grounded: bool = True
    note: str = ""

    def as_dict(self) -> dict:
        return {
            "answer": self.text,
            "provider": self.provider,
            "model": self.model,
            "grounded": self.grounded,
            "note": self.note,
            "sources": [
                {
                    "n": index + 1,
                    "title": hit.title,
                    "origin_type": hit.origin_type,
                    "origin_id": hit.origin_id,
                    "source_name": hit.source_name,
                    "source_url": hit.source_url,
                    "evidence_level": hit.evidence_level,
                    "language": hit.language,
                    "citation": hit.citation,
                    "score": round(hit.score, 6),
                }
                for index, hit in enumerate(self.sources)
            ],
        }


def _format_sources(hits: list[Hit]) -> str:
    blocks = []
    for index, hit in enumerate(hits, start=1):
        blocks.append(
            f"[{index}] {hit.title}\n"
            f"    evidence: {hit.evidence_level}; source: {hit.source_name or 'Krishi Commons'}\n"
            f"    {hit.content.strip()}"
        )
    return "\n\n".join(blocks)


# ------------------------------------------------------------- extractive

def _extractive(question: str, hits: list[Hit]) -> Answer:
    """No model: present the sources themselves, honestly labelled.

    Not a fallback that pretends to be an answer. It says what it is, so nobody mistakes
    a passage dump for generated guidance.
    """
    if not hits:
        return Answer(
            text="Nothing in the knowledge base covers this yet. It has been recorded "
                 "as a gap — ask it as a question on the platform and a KVK reviewer "
                 "can answer it.",
            sources=[], provider="none", grounded=True,
            note="No sources matched after filtering to your crop and region.",
        )

    lines = ["Nothing has been generated here — these are the most relevant recorded "
             "sources for your crop and region, in order:"]
    for index, hit in enumerate(hits[:4], start=1):
        snippet = " ".join(hit.content.split())
        if len(snippet) > 420:
            snippet = snippet[:420].rsplit(" ", 1)[0] + "…"
        lines.append(f"\n[{index}] {hit.title}\n    ({hit.evidence_level.replace('_', ' ')}) "
                     f"{snippet}")
    lines.append("\nFor anything urgent, contact your local KVK or agriculture officer.")
    return Answer(
        text="\n".join(lines), sources=hits, provider="none", grounded=True,
        note="Extractive mode: set LLM_PROVIDER to generate a written answer.",
    )


# ----------------------------------------------------------------- ollama

def _ollama(question: str, hits: list[Hit], model: str, base_url: str) -> Answer:
    prompt = (
        f"{SYSTEM_PROMPT}\n\nSources:\n{_format_sources(hits)}\n\n"
        f"Question: {question}\n\nAnswer:"
    )
    response = requests.post(
        f"{base_url.rstrip('/')}/api/generate",
        json={"model": model, "prompt": prompt, "stream": False,
              "options": {"temperature": 0.2}},
        timeout=180,
    )
    response.raise_for_status()
    return Answer(
        text=response.json().get("response", "").strip(),
        sources=hits, provider="ollama", model=model,
    )


# ----------------------------------------------------------------- hosted

def _openai(question: str, hits: list[Hit], model: str, api_key: str) -> Answer:
    response = requests.post(
        "https://api.openai.com/v1/chat/completions",
        headers={"Authorization": f"Bearer {api_key}"},
        json={
            "model": model, "temperature": 0.2,
            "messages": [
                {"role": "system", "content": SYSTEM_PROMPT},
                {"role": "user",
                 "content": f"Sources:\n{_format_sources(hits)}\n\nQuestion: {question}"},
            ],
        },
        timeout=120,
    )
    response.raise_for_status()
    text = response.json()["choices"][0]["message"]["content"].strip()
    return Answer(text=text, sources=hits, provider="openai", model=model)


def _anthropic(question: str, hits: list[Hit], model: str, api_key: str) -> Answer:
    response = requests.post(
        "https://api.anthropic.com/v1/messages",
        headers={"x-api-key": api_key, "anthropic-version": "2023-06-01"},
        json={
            "model": model, "max_tokens": 1200, "temperature": 0.2,
            "system": SYSTEM_PROMPT,
            "messages": [
                {"role": "user",
                 "content": f"Sources:\n{_format_sources(hits)}\n\nQuestion: {question}"},
            ],
        },
        timeout=120,
    )
    response.raise_for_status()
    blocks = response.json().get("content", [])
    text = "".join(b.get("text", "") for b in blocks).strip()
    return Answer(text=text, sources=hits, provider="anthropic", model=model)


# ------------------------------------------------------------------ facade

def answer(question: str, hits: list[Hit]) -> Answer:
    """Generate an answer with whichever provider is configured."""
    provider = (os.getenv("LLM_PROVIDER") or "none").strip().lower()

    if provider == "none" or not hits:
        return _extractive(question, hits)

    try:
        if provider == "ollama":
            return _ollama(question, hits,
                           os.getenv("LLM_MODEL", "llama3.1:8b"),
                           os.getenv("OLLAMA_BASE_URL", "http://localhost:11434"))
        if provider == "openai":
            key = os.getenv("OPENAI_API_KEY")
            if not key:
                raise RuntimeError("OPENAI_API_KEY is not set")
            return _openai(question, hits, os.getenv("LLM_MODEL", "gpt-4o-mini"), key)
        if provider == "anthropic":
            key = os.getenv("ANTHROPIC_API_KEY")
            if not key:
                raise RuntimeError("ANTHROPIC_API_KEY is not set")
            return _anthropic(question, hits,
                              os.getenv("LLM_MODEL", "claude-sonnet-4-5"), key)
        raise RuntimeError(f"Unknown LLM_PROVIDER: {provider}")
    except Exception as exc:
        # A generation failure must not hide the retrieval result — the sources are
        # the useful part and they are already in hand.
        log.warning("generation failed (%s); falling back to extractive", exc)
        fallback = _extractive(question, hits)
        fallback.note = f"Generation unavailable ({exc}). Showing sources instead."
        return fallback


def check_faithfulness(answer_text: str, hits: list[Hit]) -> bool:
    """A cheap, honest check: does the answer cite at least one source it was given?

    This does not verify that the claims are true — only that the answer is pointing
    at the evidence. Real faithfulness is measured by hand on a sample in the
    evaluation harness, and this is not a substitute for that.
    """
    if not hits:
        return True
    return any(f"[{index}]" in answer_text for index in range(1, len(hits) + 1))
