"""THE COMMON KEY.

Every ingested fact, every retrievable chunk and every knowledge card is resolved
onto the same four-part key:

    (crop_id, zone_id, season, stage_id)

This module is the only place that decides what that key is for a given piece of
free text. It exists because the single most damaging thing an agricultural advice
system can do is answer confidently with guidance that is correct somewhere else.
Retrieval filters on this key *before* it ranks anything by similarity, so a wrong
key here is a wrong answer downstream — which is why resolution is conservative:
when a value cannot be established, it stays ``None``, meaning "not restricted on
this axis", and the ranker treats that as weaker evidence rather than a match.

Nothing here guesses. Crop names come from a curated synonym table, districts from
a district-to-zone mapping, seasons from a month calendar, and the crop stage from
days since sowing. If a lookup misses, that is a data-quality finding, not a reason
to invent a value.
"""

from __future__ import annotations

import functools
import re
import unicodedata
from dataclasses import dataclass
from datetime import date

from . import db


# --------------------------------------------------------------------------- key

@dataclass(frozen=True)
class ContextKey:
    """Where and when a piece of guidance applies."""

    crop_id: str | None = None
    zone_id: str | None = None
    season: str | None = None
    stage_id: str | None = None

    @property
    def specificity(self) -> int:
        """How many axes are actually pinned down.

        Used to rank two otherwise equally similar documents: the one that states
        its applicability is more trustworthy than the one that says nothing, even
        though "says nothing" matches every filter.
        """
        return sum(1 for v in (self.crop_id, self.zone_id, self.season, self.stage_id)
                   if v is not None)

    def as_dict(self) -> dict[str, str | None]:
        return {
            "crop_id": self.crop_id,
            "zone_id": self.zone_id,
            "season": self.season,
            "stage_id": self.stage_id,
        }


# --------------------------------------------------------------- text normalising

_PUNCT = re.compile(r"[^\w\s]", flags=re.UNICODE)
_SPACE = re.compile(r"\s+")


def normalise(text: str) -> str:
    """Casefold, strip accents and punctuation, collapse whitespace.

    NFKC first so that the same Devanagari or Kannada string typed two ways
    compares equal — a real problem with user-entered local terms, where the same
    word arrives in several encodings.
    """
    if not text:
        return ""
    text = unicodedata.normalize("NFKC", text)
    text = text.casefold()
    text = _PUNCT.sub(" ", text)
    return _SPACE.sub(" ", text).strip()


# ------------------------------------------------------------------ crop resolver

@functools.lru_cache(maxsize=1)
def _crop_lookup() -> dict[str, str]:
    """Normalised name/synonym -> crop_id, loaded once per process."""
    table: dict[str, str] = {}
    for row in db.query("SELECT crop_id, canonical_name FROM ref_crop"):
        table[normalise(row["canonical_name"])] = row["crop_id"]
        table[normalise(row["crop_id"])] = row["crop_id"]
    for row in db.query("SELECT crop_id, synonym FROM ref_crop_synonym"):
        table.setdefault(normalise(row["synonym"]), row["crop_id"])
    return table


def resolve_crop(raw: str | None) -> str | None:
    """Resolve a crop name — local, English, or trade — to a canonical crop_id.

    Exact normalised match first, then a trigram match in the database for
    misspellings. The similarity floor is high on purpose: mistaking cotton for
    coconut because the strings look alike would be worse than returning nothing.
    """
    if not raw:
        return None
    key = normalise(raw)
    if not key:
        return None

    table = _crop_lookup()
    if key in table:
        return table[key]

    # Some sources write "Paddy (Dhan)" or "Brinjal - Long". Try the head.
    head = normalise(re.split(r"[(\-/,]", raw)[0])
    if head and head in table:
        return table[head]

    return db.scalar(
        """
        SELECT crop_id
          FROM ref_crop_synonym
         WHERE similarity(lower(synonym), %s) > 0.55
         ORDER BY similarity(lower(synonym), %s) DESC
         LIMIT 1
        """,
        (key, key),
    )


# ------------------------------------------------------------------ zone resolver

@functools.lru_cache(maxsize=1)
def _district_lookup() -> dict[tuple[str, str], str]:
    return {
        (normalise(r["state"]), normalise(r["district"])): r["zone_id"]
        for r in db.query("SELECT state, district, zone_id FROM ref_district_zone")
    }


def resolve_zone(state: str | None, district: str | None) -> str | None:
    """District (within a state) -> agro-climatic zone.

    District is the finest location this platform stores — by design, there is no
    exact-location column anywhere. The zone is what guidance actually generalises
    across: two districts of one state can be agronomically unrelated, and two
    districts in different states can be nearly identical.
    """
    if not district:
        return None
    lookup = _district_lookup()
    state_key = normalise(state or "")
    district_key = normalise(district)

    if (state_key, district_key) in lookup:
        return lookup[(state_key, district_key)]

    # District names are spelled many ways across government datasets
    # (Bengaluru/Bangalore, Belagavi/Belgaum). Fall back to a fuzzy match, scoped
    # to the state when we have one so the match cannot cross the country.
    return db.scalar(
        """
        SELECT zone_id
          FROM ref_district_zone
         WHERE (%s = '' OR lower(state) = %s)
           AND similarity(lower(district), %s) > 0.6
         ORDER BY similarity(lower(district), %s) DESC
         LIMIT 1
        """,
        (state_key, state_key, district_key, district_key),
    )


# ---------------------------------------------------------------- season resolver

@functools.lru_cache(maxsize=1)
def _season_windows() -> list[tuple[str, int, int]]:
    return [
        (r["season"], r["month_from"], r["month_to"])
        for r in db.query(
            "SELECT season, month_from, month_to FROM ref_season "
            "WHERE season NOT IN ('perennial', 'year_round', 'other')"
        )
    ]


def resolve_season(when: date | None) -> str | None:
    """Calendar date -> Indian cropping season.

    Windows wrap the year end (rabi runs October to March), hence the two-branch
    comparison rather than a simple between.
    """
    if when is None:
        return None
    month = when.month
    for season, lo, hi in _season_windows():
        if lo <= hi:
            if lo <= month <= hi:
                return season
        elif month >= lo or month <= hi:
            return season
    return None


# The platform writes a free-text season on posts and cards and does not validate it
# against its own controlled vocabulary, so values outside Vocab.SEASONS do reach the
# database (the seeded content uses "summer", which is not in the set). Rather than
# reject those rows, map the variants onto the canonical season and let the
# vocabulary stay the single source of truth.
_SEASON_ALIASES = {
    "summer": "zaid",
    "monsoon": "kharif",
    "south-west monsoon": "kharif",
    "winter": "rabi",
    "post-monsoon": "rabi",
    "annual": "year_round",
    "all year": "year_round",
    "all_year": "year_round",
}

_CANONICAL_SEASONS = {
    "kharif", "rabi", "zaid", "perennial", "year_round", "other",
}


def normalise_season(raw: str | None) -> str | None:
    """Map a season as written onto the controlled vocabulary, or None."""
    if not raw:
        return None
    key = normalise(raw).replace(" ", "_")
    if key in _CANONICAL_SEASONS:
        return key
    plain = normalise(raw)
    return _SEASON_ALIASES.get(plain) or _SEASON_ALIASES.get(key)


# ----------------------------------------------------------------- stage resolver

def resolve_stage(
    crop_id: str | None,
    sown_on: date | None,
    on: date | None = None,
    season: str | None = None,
    zone_id: str | None = None,
) -> str | None:
    """Crop stage from days since sowing.

    Sowing date beats calendar date: two farmers in the same district in the same
    week can be six weeks apart in crop stage, and the stage is what decides
    whether a piece of advice is useful or actively harmful. Asking for a sowing
    date is one question; asking a farmer to self-report "flowering stage" is
    jargon.
    """
    if not crop_id or sown_on is None:
        return None
    reference = on or date.today()
    days = (reference - sown_on).days
    if days < 0:
        return None

    return db.scalar(
        """
        SELECT stage_id
          FROM ref_crop_calendar
         WHERE crop_id = %s
           AND (%s::text IS NULL OR season  IS NULL OR season  = %s::text)
           AND (%s::text IS NULL OR zone_id IS NULL OR zone_id = %s::text)
           AND %s::int BETWEEN days_from_sowing_low AND days_from_sowing_high
         ORDER BY (zone_id IS NOT NULL) DESC, (season IS NOT NULL) DESC
         LIMIT 1
        """,
        (crop_id, season, season, zone_id, zone_id, days),
    )


# ------------------------------------------------------------------------ facade

def resolve(
    crop_text: str | None = None,
    state: str | None = None,
    district: str | None = None,
    when: date | None = None,
    sown_on: date | None = None,
) -> ContextKey:
    """Resolve free-text source fields into the common key, conservatively."""
    crop_id = resolve_crop(crop_text)
    zone_id = resolve_zone(state, district)
    season = resolve_season(when)
    stage_id = resolve_stage(crop_id, sown_on, when, season, zone_id)
    return ContextKey(crop_id=crop_id, zone_id=zone_id, season=season, stage_id=stage_id)


def clear_caches() -> None:
    """Drop the in-process reference caches. Call after loading reference data."""
    _crop_lookup.cache_clear()
    _district_lookup.cache_clear()
    _season_windows.cache_clear()
