# Krishi Commons — data pipeline

Ingestion, the common key, the serving layer, retrieval and evaluation.
Design rationale is in [`docs/06-ai-and-data-engineering.md`](../docs/06-ai-and-data-engineering.md).

## Setup

```powershell
docker compose up -d
cd pipeline
python -m venv .venv
./.venv/Scripts/python.exe -m pip install -r requirements.txt fastembed
```

Copy `.env.example` to `.env` at the repository root and fill it in. `PIPELINE_DB_DSN`
is the only required value.

## Commands

```powershell
python -m krishi_pipeline.cli run-all --sample     # everything, on built-in sample data
```

| Command | Does |
|---|---|
| `load-reference` | Load the curated CSVs in `reference/` into `ref_*`. Upsert, safe to repeat. |
| `ingest-kcc --sample` | Ingest the built-in synthetic Kisan Call Centre sample |
| `ingest-kcc --file kcc_2025_07.csv` | Ingest a real export from `data/raw/` |
| `ingest-prices` | Agmarknet mandi prices (needs `DATA_GOV_IN_API_KEY`) |
| `ingest-weather --days 90` | District daily weather (no key needed) |
| `ingest-advisories --folder advisories` | Parse advisory PDFs from `data/raw/advisories/` |
| `build-serving` | Rebuild `kb_document` / `kb_chunk` from clean data and the app's own tables |
| `embed` | Embed chunks with no vector, then rebuild the IVFFlat index |
| `build-eval-set --reset` | Build evaluation questions from KCC ground truth |
| `evaluate -k 5` | Run the ablation and print the results table |
| `status` | Batches, quality findings, serving counts |

## Layout

```
krishi_pipeline/
  keys.py        THE COMMON KEY — crop/zone/season/stage resolution. Read this first.
  retrieval.py   Filtered hybrid retrieval. The core contribution.
  evaluate.py    Metrics, ablation, results table.
  serving.py     Clean data + app tables -> documents, chunks, applicability.
  embed.py       ONNX embeddings via fastembed; index rebuild.
  generate.py    Grounded answer generation, pluggable provider.
  runner.py      Batch lifecycle and idempotent staging.
  quality.py     Declarative data quality checks.
  reference.py   Loads reference/*.csv.
  distil.py      AI-drafted knowledge cards, for human approval.
  cluster.py     Gap detection by clustering unanswered questions.
  speech.py      Bhashini ASR and translation.
  sample.py      Synthetic KCC sample, so a fresh clone can run.
  sources/       kcc, agmarknet, weather, advisory
reference/       Curated CSVs: zones, districts, crops, synonyms, seasons, stages, calendar
dags/            Airflow DAG calling the same functions as the CLI
```

Schema lives with the backend, in `backend/src/main/resources/db/migration/` — Flyway
owns it, so there is one definition of every table.

## Notes

- **Python 3.14** works. Embeddings run on ONNX through `fastembed`, not PyTorch,
  which is both lighter and installable where torch wheels lag. Only `vision/` needs
  torch, and nothing else depends on it.
- **The container is on port 5433**, not 5432: a native PostgreSQL service already
  owns 5432 on the development machine, and silently connecting to the wrong server is
  a long debugging session.
- `data/raw/` is git-ignored. Downloaded datasets go there.
