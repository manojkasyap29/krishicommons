-- ============================================================================
-- V3 — the three pipeline layers, plus the operational tables that make a run
--      auditable.
--
--   stg_*  staging  : raw payloads exactly as the source gave them. Never edited,
--                     never deleted. If a parser turns out to be wrong, the fix is
--                     to re-derive the clean layer, not to re-download the world.
--   cln_*  clean    : parsed, typed, de-duplicated, and resolved onto the common
--                     key. One row per real-world fact.
--   kb_*   serving  : what the API and the retrieval layer actually read —
--                     documents, their chunks, and the embeddings of those chunks.
--
-- The split exists because these three layers fail for different reasons and get
-- rebuilt on different schedules. Collapsing them means a parser bug costs you the
-- source data.
-- ============================================================================


-- ---------------------------------------------------------------- operational

-- One row per pipeline run, per source. Everything ingested points at a batch, so
-- "where did this answer come from, and when" is always answerable — the same
-- question the knowledge cards answer for human contributions.
CREATE TABLE ingest_batch (
    batch_id        BIGSERIAL PRIMARY KEY,
    source_key      TEXT        NOT NULL,
    started_at      TIMESTAMPTZ NOT NULL DEFAULT now(),
    finished_at     TIMESTAMPTZ,
    -- running | succeeded | failed
    status          TEXT        NOT NULL DEFAULT 'running',
    rows_read       BIGINT      NOT NULL DEFAULT 0,
    rows_written    BIGINT      NOT NULL DEFAULT 0,
    rows_rejected   BIGINT      NOT NULL DEFAULT 0,
    -- The high-water mark this run consumed up to, so the next run is incremental.
    watermark       TEXT,
    error_message   TEXT,
    notes           TEXT
);

CREATE INDEX idx_ingest_batch_source ON ingest_batch (source_key, started_at DESC);

-- Where each source's incremental cursor lives between runs.
CREATE TABLE ingest_watermark (
    source_key   TEXT PRIMARY KEY,
    watermark    TEXT NOT NULL,
    updated_at   TIMESTAMPTZ NOT NULL DEFAULT now()
);

-- Data quality results. Failures are recorded rather than thrown, so one bad
-- district name does not abort a 400,000-row load — but the run is still marked
-- and the dashboard still shows it.
CREATE TABLE data_quality_result (
    id            BIGSERIAL PRIMARY KEY,
    batch_id      BIGINT REFERENCES ingest_batch(batch_id) ON DELETE CASCADE,
    check_name    TEXT        NOT NULL,
    target_table  TEXT        NOT NULL,
    -- pass | warn | fail
    outcome       TEXT        NOT NULL,
    observed      NUMERIC,
    threshold     NUMERIC,
    detail        TEXT,
    checked_at    TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX idx_dq_batch ON data_quality_result (batch_id);
CREATE INDEX idx_dq_outcome ON data_quality_result (outcome, checked_at DESC);


-- ---------------------------------------------------------------- staging

-- Deliberately schema-light: one JSONB payload plus provenance. A source changing
-- its columns must never break ingestion — it should only show up as a quality
-- failure further down.
CREATE TABLE stg_record (
    id             BIGSERIAL PRIMARY KEY,
    batch_id       BIGINT      NOT NULL REFERENCES ingest_batch(batch_id) ON DELETE CASCADE,
    source_key     TEXT        NOT NULL,
    -- Stable identity of the row at the source. Together with source_key this is
    -- what makes re-running a load idempotent instead of duplicating.
    source_row_id  TEXT        NOT NULL,
    -- Hash of the payload: lets a re-run tell "already seen" from "changed".
    payload_hash   TEXT        NOT NULL,
    payload        JSONB       NOT NULL,
    ingested_at    TIMESTAMPTZ NOT NULL DEFAULT now(),
    UNIQUE (source_key, source_row_id)
);

CREATE INDEX idx_stg_batch ON stg_record (batch_id);
CREATE INDEX idx_stg_payload ON stg_record USING gin (payload);


-- ---------------------------------------------------------------- clean

-- Kisan Call Centre question/answer pairs: real farmer questions with the answer a
-- KVK officer gave. This is simultaneously the best seed corpus available and the
-- only honest evaluation set — the questions were not written by us.
CREATE TABLE cln_kcc_query (
    id              BIGSERIAL PRIMARY KEY,
    source_row_id   TEXT        NOT NULL UNIQUE,
    batch_id        BIGINT      REFERENCES ingest_batch(batch_id),
    asked_on        DATE,
    state           TEXT,
    district        TEXT,
    -- The common key, resolved at clean time.
    crop_id         TEXT REFERENCES ref_crop(crop_id),
    zone_id         TEXT REFERENCES ref_zone(zone_id),
    season          TEXT REFERENCES ref_season(season),
    category        TEXT,
    question        TEXT        NOT NULL,
    answer          TEXT,
    raw_crop_text   TEXT,
    language        TEXT        NOT NULL DEFAULT 'en',
    created_at      TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX idx_kcc_key    ON cln_kcc_query (crop_id, zone_id, season);
CREATE INDEX idx_kcc_place  ON cln_kcc_query (state, district);
CREATE INDEX idx_kcc_asked  ON cln_kcc_query (asked_on);

-- Daily mandi prices. Not knowledge, but the most common question farmers actually
-- ask, and cheap to answer exactly instead of approximately.
CREATE TABLE cln_market_price (
    id             BIGSERIAL PRIMARY KEY,
    source_row_id  TEXT NOT NULL UNIQUE,
    batch_id       BIGINT REFERENCES ingest_batch(batch_id),
    priced_on      DATE NOT NULL,
    state          TEXT NOT NULL,
    district       TEXT,
    market         TEXT NOT NULL,
    crop_id        TEXT REFERENCES ref_crop(crop_id),
    raw_commodity  TEXT NOT NULL,
    variety        TEXT,
    grade          TEXT,
    min_price      NUMERIC(12, 2),
    max_price      NUMERIC(12, 2),
    modal_price    NUMERIC(12, 2),
    unit           TEXT NOT NULL DEFAULT 'INR/quintal',
    CHECK (min_price IS NULL OR max_price IS NULL OR min_price <= max_price)
);

CREATE INDEX idx_price_lookup ON cln_market_price (crop_id, state, priced_on DESC);
CREATE INDEX idx_price_market ON cln_market_price (market, priced_on DESC);

-- Daily district weather, used to put an answer in context ("you are in a dry
-- spell") rather than to forecast anything ourselves.
CREATE TABLE cln_weather_daily (
    id             BIGSERIAL PRIMARY KEY,
    source_row_id  TEXT NOT NULL UNIQUE,
    batch_id       BIGINT REFERENCES ingest_batch(batch_id),
    observed_on    DATE NOT NULL,
    state          TEXT NOT NULL,
    district       TEXT NOT NULL,
    zone_id        TEXT REFERENCES ref_zone(zone_id),
    rainfall_mm    NUMERIC(8, 2),
    temp_min_c     NUMERIC(5, 2),
    temp_max_c     NUMERIC(5, 2),
    humidity_pct   NUMERIC(5, 2),
    UNIQUE (state, district, observed_on)
);

CREATE INDEX idx_weather_place ON cln_weather_daily (district, observed_on DESC);


-- ---------------------------------------------------------------- serving

-- Every retrievable thing, whatever it came from: an ICAR practice document, a KCC
-- answer, a published knowledge card, a transcribed oral account. One table, so
-- retrieval does not have to know the difference — but origin_type and origin_id
-- keep the provenance, so an answer can always name its source.
CREATE TABLE kb_document (
    doc_id         BIGSERIAL PRIMARY KEY,
    -- knowledge_card | kcc_answer | advisory | oral_account | practice_guide
    origin_type    TEXT        NOT NULL,
    origin_id      TEXT        NOT NULL,
    title          TEXT        NOT NULL,
    source_name    TEXT,
    source_url     TEXT,
    language       TEXT        NOT NULL DEFAULT 'en',
    -- Mirrors the knowledge card's own labels. An ingested government advisory is
    -- research_backed; a single KCC answer is expert_reviewed at best.
    evidence_level TEXT        NOT NULL DEFAULT 'field_experience',
    published_on   DATE,
    retrieved_at   TIMESTAMPTZ NOT NULL DEFAULT now(),
    superseded_by  BIGINT REFERENCES kb_document(doc_id),
    UNIQUE (origin_type, origin_id, language)
);

CREATE INDEX idx_kb_doc_origin ON kb_document (origin_type, origin_id);
CREATE INDEX idx_kb_doc_live   ON kb_document (origin_type) WHERE superseded_by IS NULL;

-- A chunk is the unit that gets embedded and retrieved. 384 dimensions matches
-- intfloat/multilingual-e5-small, which is small enough to run on a laptop and
-- handles Indic scripts — the two constraints that actually decide this.
CREATE TABLE kb_chunk (
    chunk_id      BIGSERIAL PRIMARY KEY,
    doc_id        BIGINT      NOT NULL REFERENCES kb_document(doc_id) ON DELETE CASCADE,
    chunk_index   INT         NOT NULL,
    content       TEXT        NOT NULL,
    token_count   INT,
    embedding     vector(384),
    -- Set when the text changes, so re-embedding only touches what moved.
    content_hash  TEXT        NOT NULL,
    embedded_at   TIMESTAMPTZ,
    UNIQUE (doc_id, chunk_index)
);

-- Full-text search over the chunk, for the keyword half of hybrid retrieval.
-- 'simple' rather than 'english': the corpus is multilingual, and English stemming
-- actively damages transliterated Indic words.
ALTER TABLE kb_chunk
    ADD COLUMN content_tsv tsvector
    GENERATED ALWAYS AS (to_tsvector('simple', content)) STORED;

CREATE INDEX idx_chunk_tsv ON kb_chunk USING gin (content_tsv);

-- IVFFlat over cosine distance. Built after the table is populated — an empty
-- IVFFlat index has no useful centroids — so the pipeline reindexes post-load.
CREATE INDEX idx_chunk_embedding ON kb_chunk
    USING ivfflat (embedding vector_cosine_ops) WITH (lists = 100);

CREATE INDEX idx_chunk_unembedded ON kb_chunk (chunk_id) WHERE embedding IS NULL;

-- THE COMMON KEY, applied to a document. A document can be valid for several
-- combinations (one advisory covering two crops), hence a separate table rather
-- than columns. NULL means "not restricted on this axis", which is different from
-- and much weaker than a stated value.
CREATE TABLE kb_document_context (
    id         BIGSERIAL PRIMARY KEY,
    doc_id     BIGINT NOT NULL REFERENCES kb_document(doc_id) ON DELETE CASCADE,
    crop_id    TEXT REFERENCES ref_crop(crop_id),
    zone_id    TEXT REFERENCES ref_zone(zone_id),
    season     TEXT REFERENCES ref_season(season),
    stage_id   TEXT REFERENCES ref_crop_stage(stage_id),
    -- How the key was decided: stated by the author, parsed from the text, or
    -- inferred by a model. An inferred context should not carry the same weight
    -- as one a KVK scientist typed, and the ranker is told which it is.
    confidence TEXT NOT NULL DEFAULT 'stated'
);

CREATE INDEX idx_doc_context_lookup ON kb_document_context (crop_id, zone_id, season);
CREATE INDEX idx_doc_context_doc    ON kb_document_context (doc_id);


-- ---------------------------------------------------------------- evaluation

-- The held-out question set and what the system answered, so a change in the
-- retrieval layer can be measured instead of guessed at.
CREATE TABLE eval_question (
    question_id    BIGSERIAL PRIMARY KEY,
    -- kcc_holdout | expert_written
    origin         TEXT NOT NULL,
    question       TEXT NOT NULL,
    reference_answer TEXT,
    crop_id        TEXT REFERENCES ref_crop(crop_id),
    zone_id        TEXT REFERENCES ref_zone(zone_id),
    season         TEXT REFERENCES ref_season(season),
    state          TEXT,
    district       TEXT,
    language       TEXT NOT NULL DEFAULT 'en',
    created_at     TIMESTAMPTZ NOT NULL DEFAULT now()
);

-- Which documents a human judged relevant: the ground truth recall is measured on.
CREATE TABLE eval_relevance (
    question_id  BIGINT NOT NULL REFERENCES eval_question(question_id) ON DELETE CASCADE,
    doc_id       BIGINT NOT NULL REFERENCES kb_document(doc_id) ON DELETE CASCADE,
    grade        INT    NOT NULL CHECK (grade BETWEEN 0 AND 3),
    judged_by    TEXT,
    PRIMARY KEY (question_id, doc_id)
);

CREATE TABLE eval_run (
    run_id       BIGSERIAL PRIMARY KEY,
    -- The configuration under test, e.g. "hybrid+filter" vs "vector-only".
    variant      TEXT        NOT NULL,
    started_at   TIMESTAMPTZ NOT NULL DEFAULT now(),
    finished_at  TIMESTAMPTZ,
    notes        TEXT
);

CREATE TABLE eval_result (
    id              BIGSERIAL PRIMARY KEY,
    run_id          BIGINT NOT NULL REFERENCES eval_run(run_id) ON DELETE CASCADE,
    question_id     BIGINT NOT NULL REFERENCES eval_question(question_id) ON DELETE CASCADE,
    retrieved_doc_ids BIGINT[] NOT NULL DEFAULT '{}',
    generated_answer  TEXT,
    recall_at_k     NUMERIC(5, 4),
    reciprocal_rank NUMERIC(5, 4),
    -- The project's own metric: were the cited sources valid for the asked region?
    region_correct  BOOLEAN,
    faithful        BOOLEAN,
    latency_ms      INT,
    UNIQUE (run_id, question_id)
);

CREATE INDEX idx_eval_result_run ON eval_result (run_id);
