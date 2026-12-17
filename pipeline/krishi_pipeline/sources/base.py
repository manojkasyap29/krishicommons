"""What a source has to provide.

Two steps, deliberately separate:

    extract(batch)    -> yields (source_row_id, payload) pairs into staging
    transform(batch)  -> staging -> clean, resolving the common key

Keeping them apart is what makes the staging layer worth having: a transform can be
re-run over existing staging rows after a parser fix, with no network access and no
risk of losing the original payload.
"""

from __future__ import annotations

from collections.abc import Iterator
from typing import Any, Protocol

from ..runner import Batch


class Source(Protocol):
    SOURCE_KEY: str

    def extract(self, batch: Batch, **options: Any) -> Iterator[tuple[str, dict[str, Any]]]:
        ...

    def transform(self, batch: Batch) -> int:
        ...


def first_present(payload: dict[str, Any], *names: str) -> str | None:
    """Return the first non-empty value among several possible column names.

    Government CSV exports rename columns between releases — StateName, state_name
    and State all appear for the same field across years of the same dataset. This
    keeps that mess in one place instead of spread through the transforms.
    """
    for name in names:
        value = payload.get(name)
        if value is None:
            continue
        text = str(value).strip()
        if text and text.lower() not in {"na", "n/a", "null", "-", "nil"}:
            return text
    return None
