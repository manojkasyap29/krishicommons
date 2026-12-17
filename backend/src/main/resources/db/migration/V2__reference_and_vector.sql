-- ============================================================================
-- V2 — pgvector, and the reference tables that define THE COMMON KEY.
--
-- Everything the retrieval layer does depends on one idea: a piece of agronomic
-- guidance is only valid for a particular (crop, place, season, crop stage).
-- Advice that is true for ragi in the eastern dry zone of Karnataka in kharif
-- is not true for the same crop in Rajasthan, and is not true for the same field
-- four months later. A knowledge base that cannot express that distinction will
-- confidently return the wrong answer, which is the exact failure this project
-- exists to prevent.
--
-- So every ingested document, every chunk of it, and every knowledge card is
-- tagged with the same four-part key, and retrieval filters on that key BEFORE
-- it ranks anything by similarity.
-- ============================================================================

CREATE EXTENSION IF NOT EXISTS vector;
-- pg_trgm backs the fuzzy side of local-term lookup: a grower types a village
-- name with a different spelling than the one we stored.
CREATE EXTENSION IF NOT EXISTS pg_trgm;


-- ---------------------------------------------------------------- 1. crop

CREATE TABLE ref_crop (
    crop_id         TEXT PRIMARY KEY,
    canonical_name  TEXT NOT NULL,
    scientific_name TEXT,
    -- field_crop | horticulture | plantation | fodder | livestock | fishery
    category        TEXT NOT NULL,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT now()
);

-- Local, regional and trade names all resolve to one crop_id. This is the table
-- that lets a question asked as "avare" reach a card written about field bean.
CREATE TABLE ref_crop_synonym (
    id         BIGSERIAL PRIMARY KEY,
    crop_id    TEXT NOT NULL REFERENCES ref_crop(crop_id) ON DELETE CASCADE,
    synonym    TEXT NOT NULL,
    language   TEXT NOT NULL DEFAULT 'en',
    -- local_name | transliteration | trade_name | misspelling
    kind       TEXT NOT NULL DEFAULT 'local_name',
    UNIQUE (synonym, language)
);

CREATE INDEX idx_crop_synonym_trgm ON ref_crop_synonym USING gin (synonym gin_trgm_ops);


-- ---------------------------------------------------------------- 2. place

-- The Planning Commission's 15 agro-climatic zones. District is what we show the
-- user (it is also the finest location this platform stores, by design), but the
-- zone is what guidance actually travels across: two districts in one state can
-- be agronomically unrelated, and two districts in different states can be near
-- identical.
CREATE TABLE ref_zone (
    zone_id      TEXT PRIMARY KEY,
    name         TEXT NOT NULL,
    description  TEXT,
    rainfall_mm_low  INT,
    rainfall_mm_high INT
);

CREATE TABLE ref_district_zone (
    state     TEXT NOT NULL,
    district  TEXT NOT NULL,
    zone_id   TEXT NOT NULL REFERENCES ref_zone(zone_id),
    PRIMARY KEY (state, district)
);

CREATE INDEX idx_district_zone_zone ON ref_district_zone (zone_id);


-- ---------------------------------------------------------------- 3. season + stage

CREATE TABLE ref_season (
    season      TEXT PRIMARY KEY,
    name        TEXT NOT NULL,
    month_from  INT  NOT NULL CHECK (month_from BETWEEN 1 AND 12),
    month_to    INT  NOT NULL CHECK (month_to   BETWEEN 1 AND 12)
);

-- Ordered so "is this advice for a later stage than the farmer is at?" is a
-- comparison, not a lookup.
CREATE TABLE ref_crop_stage (
    stage_id     TEXT PRIMARY KEY,
    name         TEXT NOT NULL,
    sort_order   INT  NOT NULL
);

-- Typical sowing windows, so a crop stage can be inferred from a sowing date
-- rather than demanded from the farmer. Days are from sowing.
CREATE TABLE ref_crop_calendar (
    id            BIGSERIAL PRIMARY KEY,
    crop_id       TEXT NOT NULL REFERENCES ref_crop(crop_id) ON DELETE CASCADE,
    zone_id       TEXT REFERENCES ref_zone(zone_id),
    season        TEXT REFERENCES ref_season(season),
    stage_id      TEXT NOT NULL REFERENCES ref_crop_stage(stage_id),
    days_from_sowing_low  INT NOT NULL,
    days_from_sowing_high INT NOT NULL,
    CHECK (days_from_sowing_low <= days_from_sowing_high)
);

CREATE INDEX idx_crop_calendar_lookup ON ref_crop_calendar (crop_id, season, zone_id);
