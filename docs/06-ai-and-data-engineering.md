# AI and data engineering

How the answering layer works, why it is built this way, and what it is measured on.

---

## 1. The claim

> Questions are answered **only from sources recorded as applying to the asker's own
> crop and agro-climatic zone**, and every claim names the source it came from, with
> its evidence label attached.

That is the contribution. Ordinary retrieval-augmented generation — embed the
question, take the nearest chunks, generate — is not a contribution, and on this
corpus it is actively harmful: "what do I spray for whitefly" has an excellent nearest
neighbour written for a different crop in a different climate in a different month,
and a language model will present it with complete confidence.

---

## 2. The common key

Everything rests on one idea. A piece of agronomic guidance is only valid for a
particular:

```
(crop, agro-climatic zone, season, crop stage)
```

Every ingested document, every retrievable chunk and every knowledge card is resolved
onto that key, and retrieval **filters on it before it ranks anything**.

Resolution lives in exactly one place — [`pipeline/krishi_pipeline/keys.py`](../pipeline/krishi_pipeline/keys.py) — and is deliberately conservative. Nothing is guessed:

| Axis | Resolved from | Notes |
|---|---|---|
| **crop** | curated synonym table | Local, trade and misspelled names. Exact match, then head-of-string, then a trigram match with a high floor. This is what lets a question about *avare* reach a card about field bean. |
| **zone** | district → zone mapping | District is the finest location the platform stores, by design. The zone is what guidance generalises across: two districts of one state can be agronomically unrelated. Historic district names (Bangalore, Alleppey, Poona) are mapped explicitly, because government datasets use them. |
| **season** | month windows | Rabi wraps the year end, so the comparison is two-branch. |
| **stage** | days since sowing | Sowing date beats calendar date — two farmers in one district in one week can be six weeks apart in crop stage, and the stage decides whether advice is useful or harmful. |

When a value cannot be established it stays `NULL`, meaning "not restricted on this
axis". That is a legitimate match (national guidance) but it scores lower, so a card
written for this exact zone outranks a generic one.

### Hard filters versus soft signals

Only **crop** and **zone** are hard filters. This distinction was found by testing,
not by design: filtering on season as well looked right and was wrong. Season is a
property of the *question*, not of the asker. A farmer in December asking why her
kharif ragi went yellow is asking about July, and hard-filtering to the current season
silently dropped the one Kisan Call Centre answer that addressed her question exactly.

Crop and place are facts about the asker that cannot be stale. Season and crop stage
are guesses about intent, so they **boost** rather than exclude.

---

## 3. Data engineering

Three layers, because they fail for different reasons and get rebuilt on different
schedules.

```
  sources ──▶ stg_*  staging   raw payloads, never edited, never deleted
                ↓
              cln_*  clean     parsed, typed, de-duplicated, keyed
                ↓
              kb_*   serving   documents + chunks + embeddings
```

Collapsing them means a parser bug costs you the source data.

### What is ingested

| Source | Why |
|---|---|
| **Kisan Call Centre** query data (data.gov.in) | Real farmer questions with the officer's reply. Simultaneously the best seed corpus available and the only honest evaluation set — the questions were not written by us. |
| **Agmarknet** mandi prices | The question farmers ask most often. Never embedded: a vector search over numbers is a worse way to answer "what is tomato selling for" than two lines of SQL. |
| **Weather** (Open-Meteo) | Puts an answer in context ("you are three weeks into a dry spell"). Never used to forecast — that is IMD's job and getting it wrong here would be dangerous. |
| **ICAR / KVK advisory PDFs** | The authoritative agronomy. Parsing them is most of the work, which is why it belongs in a pipeline and not in a hand-copied seed file. |

### Guarantees

- **Idempotent.** Staging is keyed on `(source_key, source_row_id)` and upserted on a
  payload hash. Loading the same file twice writes the same rows once; an unchanged
  file reports zero writes. This matters because the fix for almost every pipeline bug
  is "run it again", and that is only safe if re-running is free.
- **Incremental.** Each source keeps a watermark in `ingest_watermark`.
- **Auditable.** Every row points at an `ingest_batch` with counts, status and a
  watermark. "Where did this come from and when" is answerable for machine-ingested
  data the same way knowledge cards answer it for human contributions.
- **Quality is recorded, not raised.** One malformed district in a 400,000-row extract
  must not abort the load — but it must not vanish either. Checks write to
  `data_quality_result`; only a check marked `blocking` stops a run.

### Quality checks

| Check | Guards against |
|---|---|
| `kcc_question_not_blank` *(blocking)* | A row that can never be retrieved or evaluated |
| `kcc_crop_resolution_rate` ≥ 0.70 | Missing local crop names in the synonym table |
| `kcc_zone_resolution_rate` ≥ 0.80 | Unmapped districts — which make a row unretrievable by region |
| `kcc_no_future_dates` | A date parsed with the wrong format |
| `price_modal_within_band` | A column mapping error |
| `price_non_negative` *(blocking)* | Never a real observation |
| `every_document_has_a_chunk` | A document that exists but can never be found |
| `chunks_embedded` ≥ 0.99 | Silent halving of recall for exactly the multilingual queries vectors were added for |
| `documents_have_applicability` ≥ 0.85 | Documents that match every regional filter |

---

## 4. Retrieval

[`pipeline/krishi_pipeline/retrieval.py`](../pipeline/krishi_pipeline/retrieval.py)

```
1. RESOLVE  the asker's context — crop, zone, season, stage
2. FILTER   to documents valid for that context (or explicitly unrestricted)
3. RANK     inside that set: vector similarity fused with keyword search
4. BOOST    by stated applicability and evidence label
```

- **Hybrid, fused with Reciprocal Rank Fusion** (k = 60, the value from the original
  paper, deliberately not tuned — tuning it on the evaluation questions would make the
  reported numbers meaningless).
- **Keyword search uses the `simple` text-search configuration**, not `english`.
  English stemming damages transliterated Indic words, which are exactly what a farmer
  is most likely to type.
- **Evidence weighting is a stated editorial position, not a learned weight.** A field
  report is genuinely useful and genuinely weaker than a package of practice, and the
  ranking says so even when the field report is a slightly better textual match.
- **One source, one hit.** An oral account stored as both a Kannada transcript and an
  English translation is the same testimony, not two.

Everything runs in **one PostgreSQL query** — the regional filter is ordinary SQL and
the similarity ranking is `pgvector` SQL — which is why there is no second datastore to
keep in sync.

### Variants

Every configuration is selectable by name, so the ablation is a parameter rather than a
code change:

| Variant | What it isolates |
|---|---|
| `hybrid_filtered` | The full system |
| `hybrid_unfiltered` | What the common key is worth |
| `vector_only` | What keyword search adds for local terms |
| `keyword_only` | Lexical baseline |
| `vector_only_unfiltered` | The naive baseline almost every RAG tutorial builds |

---

## 5. Generation

Three rules, enforced in the prompt and checkable afterwards:

1. **Only what the sources say.** Anything unsupported must be declined, not filled in.
2. **Every claim carries its source number.**
3. **Escalate anything urgent** to the local KVK or veterinary officer. This is
   community knowledge, not a prescription.

The provider is pluggable (`ollama`, `openai`, `anthropic`, `none`), and `none` is a
first-class option rather than a failure mode: it returns the retrieved passages,
labelled as such. The retrieval work is what this project is about and it should be
inspectable without a model in the way.

---

## 6. Evaluation

[`pipeline/krishi_pipeline/evaluate.py`](../pipeline/krishi_pipeline/evaluate.py)

| Metric | Question it answers |
|---|---|
| **Recall@k** | Was a relevant document retrieved at all? |
| **MRR** | How high up was the first relevant one? |
| **Region correct** | Were the cited sources actually valid for the asked region? *This project's own metric.* |
| **Latency** | Mean and p95 milliseconds per question |

A document counts as **region correct** if it states the asked zone or states no zone.
It counts as wrong if it states a *different* zone — which is precisely the failure the
whole design exists to prevent, and which a recall score cannot see.

### An honest limitation

The default question set is held-out Kisan Call Centre queries, with the record that
same call produced as ground truth. Those records are indexed **with their question
text included**, which helps real users but makes this a *known-item* task. The
benchmark is therefore **optimistic about absolute recall**. It remains sound for
comparing variants, because every variant faces the same advantage.

---

## 7. Everything else

| Piece | Status |
|---|---|
| **AI-assisted distillation** (`distil.py`) | Drafts a knowledge card from a thread for a human to approve. The highest-leverage AI in the project: distillation needs a KVK scientist and there are ~730 KVKs for ~100 million farm households. The model drafts; it may not publish, may not claim `research_backed`, and may not invent an applicability. |
| **Gap clustering** (`cluster.py`) | Embeds unanswered questions, clusters them, and surfaces clusters no card covers. Turns the gaps board from a list into a writing queue. |
| **Leaf disease classifier** (`vision/`) | ResNet-18 transfer learning on PlantVillage. **PlantVillage is detached leaves on plain backgrounds; field accuracy is materially lower, and the report must say so.** Low-confidence predictions are refused and routed to a human. |
| **Indic speech** (`speech.py`) | Bhashini ASR and translation for recorded audio. Live dictation in the composer already uses the browser's own engine, with nothing sent anywhere. Machine translation enters the platform's existing review workflow as a draft — a translator still cannot approve their own work. |

---

## 8. Running it

```bash
docker compose up -d                                  # Postgres 16 + pgvector on :5433
cd pipeline && python -m venv .venv
./.venv/Scripts/python.exe -m pip install -r requirements.txt fastembed
./.venv/Scripts/python.exe -m krishi_pipeline.cli run-all --sample
./.venv/Scripts/python.exe -m krishi_pipeline.cli build-eval-set --reset
./.venv/Scripts/python.exe -m krishi_pipeline.cli evaluate -k 5
```

Then the AI service, and the app:

```bash
uvicorn ai_service.main:app --port 8100
cd backend  && mvn spring-boot:run -Dspring-boot.run.profiles=postgres
cd frontend && npm run dev
```

`/ask` in the web app is the whole loop end to end.
