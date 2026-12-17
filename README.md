# Krishi Commons

India's community-built **knowledge commons** for agriculture and allied livelihoods — a
Reddit-style discussion layer whose good threads are distilled into **structured, cited,
versioned knowledge cards**, in the languages the people who hold that knowledge actually speak.

This repository holds the design documents in [`docs/`](docs/00-README.md) and a working
full-stack build: **Spring Boot + React + PostgreSQL/H2**, installable as a PWA.

> **Demo build.** Authentication is deliberately in dummy mode — any identifier signs you in and
> any OTP code is accepted. Everything else (moderation, evidence labels, media compression,
> rate limiting, translations, notifications, export) is real.

---

## The answering layer

Beyond the platform itself there is a **retrieval and answering layer**, documented in
[`docs/06-ai-and-data-engineering.md`](docs/06-ai-and-data-engineering.md):

> Questions are answered **only from sources recorded as applying to the asker's own
> crop and agro-climatic zone**, and every claim names the source it came from, with
> its evidence label attached.

```
pipeline/     ingestion, the common key, retrieval, evaluation  (Python)
ai_service/   FastAPI service the Spring API proxies            (Python)
vision/       leaf disease classifier, transfer learning        (PyTorch)
```

Measured on held-out Kisan Call Centre questions, filtering by agro-climatic zone
takes **region correctness from 37.5% to 100%** against a naive vector-only baseline,
with no loss of recall. Run `python -m krishi_pipeline.cli evaluate` to reproduce the
table.

## Prerequisites

| Tool    | Version used                           |
| ------- | -------------------------------------- |
| JDK     | 17                                     |
| Maven   | 3.9+                                   |
| Node.js | 20+ (built on 22)                      |
| Python  | 3.11+ (built on 3.14) — pipeline and AI service |
| Docker  | PostgreSQL 16 + pgvector               |
| ffmpeg  | optional — only for video transcoding |

---

## Run it

Two terminals.

**1. Backend** (port 8080):

```bash
cd backend && mvn spring-boot:run
```

**2. Frontend** (port 5173):

```bash
cd frontend && npm install && npm run dev
```

Then open **http://localhost:5173**.

The database is in-memory H2, re-seeded on every start with pilot content: 10 contributors,
11 communities, 12 discussions, 5 knowledge cards, 19 local terms, 4 organisations, 3
translations and 3 oral accounts. The H2 console is at `http://localhost:8080/h2` (JDBC URL `jdbc:h2:mem:krishi`,
user `sa`, blank password).

### Signing in

Any phone number, name or text works, and any OTP code is accepted. The sign-in page also
offers four seeded contributors — start as **Dr. Anita Sharma** (KVK scientist) to see the
moderator powers: resolving reports and distilling discussions into knowledge cards.

### The one flow worth trying

```
Discussions → open a thread → "Distil into a knowledge card"
            → fill the summary and applicability → card is created, cited and versioned
            → translate it → export it → find it again from search or the knowledge base
```

That loop — post, discuss, distil, translate, reuse — is the whole product thesis. Everything
else supports it. The oral archive is the same loop starting from a recording instead of a
post: **Oral archive → open an account → "Distil into a card"**, and the card cites the
speaker.

### Testing the PWA

The service worker is registered in production builds only (a stale shell in dev is far more
confusing than no offline support):

```bash
cd frontend && npm run build && npm run preview
```

Open the preview URL, install it from the browser's address bar, then go offline: saved cards
and pages you have already opened stay readable, and an offline banner appears.

---

## Switching to PostgreSQL

PostgreSQL is required for the answering layer (it holds the embeddings, via pgvector).

```bash
cp .env.example .env          # then fill it in; nothing in it is a real secret
docker compose up -d          # PostgreSQL 16 + pgvector on host port 5433
cd backend && mvn spring-boot:run -Dspring-boot.run.profiles=postgres
```

Credentials come from the environment — `KRISHI_DB_PASSWORD`, `KRISHI_AUTH_SECRET` —
and are never committed. Flyway owns the schema: `ddl-auto` is `validate` on Postgres,
so a schema change is a numbered migration in
`backend/src/main/resources/db/migration/`, never an implicit alter.

The container listens on **5433**, not 5432, because a native PostgreSQL service often
already owns 5432 and silently connecting to the wrong server is a long debugging
session.

Then the pipeline and the AI service:

```bash
cd pipeline
python -m venv .venv && ./.venv/Scripts/python.exe -m pip install -r requirements.txt fastembed
./.venv/Scripts/python.exe -m krishi_pipeline.cli run-all --sample
cd .. && uvicorn ai_service.main:app --port 8100
```

`/ask` in the web app then runs the whole loop.

---

## What is implemented

### The knowledge layer (the differentiator)

- Convert any discussion into a knowledge card, with the originating thread cited automatically.
- Applicability recorded explicitly: states, districts, climate note, season.
- Full revision history with a change note per version, shown as a lineage trail.
- Status workflow `draft` → `under_review` → `published`; publishing is blocked without a source.
- Four evidence levels (field experience, community confirmed, expert reviewed, research
  backed) shown on every post and card. Votes never change an evidence level.

### Multilingual knowledge

- Seven languages seeded; cards carry **community translations** as their own reviewable
  records, each with a translator, a reviewer and a status.
- A translator **cannot** mark their own translation reviewed — a second speaker must. It is
  the only safeguard that means anything when nobody on the team reads the language.
- A language switcher on each card; an unreviewed translation is labelled as such and shown
  beside the original.

### The oral knowledge archive

The deepest agricultural knowledge in India belongs to people who will never type a post. It
is not being lost because it is wrong — it is being lost because nobody wrote it down in time.

- **Record straight from the browser** (MediaRecorder), or upload a file. No app install, no
  equipment: a grandchild with a phone can capture an elder standing in the field.
- **The speaker is not the contributor.** The speaker is credited as the holder of the
  knowledge; whoever recorded it is credited only for the recording. When an account is
  distilled into a knowledge card, the citation names the speaker.
- **Consent is a stored field, not an assumption.** Recording someone and publishing them is
  something done *to* a person. Each account records who confirmed they agreed and what they
  were told, shown publicly, and nothing can be published without it.
- **A transcript is required to publish.** Audio alone cannot be searched, translated or
  quoted, so it would not be findable later. Transcripts can be dictated using the same speech
  engine as the composer.
- Transcript in the language spoken, plus an optional translation, with a reader-facing
  language switcher.
- Accounts are **citable and distillable**: an oral account can become a knowledge card, and
  appears in that card's sources as a recorded account linking back to the audio.

Seeded with three accounts in Kannada, Malayalam and Marathi — reading the pre-monsoon sky
before sowing ragi, the njattuvela planting calendar with pokkali rice/shrimp alternation, and
recognising a cow going off days before she stops eating.

### The local terminology dictionary

Searchable across the local script, its transliteration and the standard name — because a
grower who knows a pest by its village name will never reach a card that calls it something
else. Also wired into global search. Seeded with 19 real terms across Kannada, Malayalam,
Marathi, Hindi, Tamil and Telugu, including *njattuvela* (the Kerala star-based planting
calendar) and *avare* (the field bean from the ragi intercropping thread).

### The knowledge-gaps board

Most platforms only show what they have. `/gaps` shows what is missing: unanswered questions
oldest-first, topics with questions but no card, cards held under review, and knowledge that
exists in only one language.

### Community layer

- Eight structured post types with per-type composing templates — there is no generic "post".
- Layered communities across domain, geography and profession axes.
- Multi-axis tagging (domain, crop, livestock, fishery, location, season, method).
- Nested comments, "useful" votes, saves, and structured signals
  (*I tried this*, *Worked in my region*, *Needs verification*).
- **Voice input** in the composer via the browser's own speech engine, in the contributor's
  language. Nothing is sent to us for recognition.
- **Following and notifications** — you follow a thread automatically when you post or reply to
  it, and hear about answers even a season later. Deliberately quiet: no engagement loop.

### Organisations

FPO, co-operative, KVK, university and NGO pages that make verification **social rather than
bureaucratic**. Instead of asking a farmer to upload land records, a body that already knows
them vouches publicly — and each page states in its own words exactly what its badge does and
does not cover.

### Trust and safety

- **Role-gated knowledge layer.** Publishing a card, setting an evidence level and
  deciding a report require a `scientist` or `kvk_staff` role, enforced in the service
  layer and covered by tests. Signing in cannot raise an existing account's role, and
  outside demo mode a caller cannot claim a moderator role at sign-up.
- Open moderation queue: report, review, action or dismiss, with every decision attributed.
- Actioning a report removes the content from public view and recounts the thread.
- Verification states and a reputation score earned from contribution, not followers.
- Per-caller token-bucket rate limiting with `429` + `Retry-After` and `X-RateLimit-Remaining`.

### Open knowledge

Published cards export as **Markdown or JSON** carrying applicability, evidence level, sources,
attribution and a citation line. Drafts and under-review cards are refused: guidance leaving
the platform without its caveats is exactly the failure this project exists to avoid.

### Media pipeline

- Uploads validated by **magic bytes**, not the filename or client content type. Images,
  video and spoken-word audio are each handled on their own path.
- Compression runs on a **bounded async worker**, never on a request thread.
- Images are downscaled to 1600px and re-encoded, which also **strips EXIF/GPS** — a privacy
  requirement. Measured: a 5.7 MB upload stored at 231 KB (96% smaller).
- Video transcodes via ffmpeg when present; audio is re-encoded to 48 kbps mono, which is ample
  for speech and often a fraction of the original. Without ffmpeg the original is served
  unchanged rather than failing the upload.

### Offline and installable

A real PWA: manifest, generated icons, app shortcuts, and a service worker that serves the
cached shell for any route, keeps the last successful response for every API read, and shows an
honest offline banner. Writes are never cached or queued — a failed write must surface as a
failure.

### Privacy by design

District-level location only — there is no exact-location column anywhere in the schema. Phone
numbers are stored for sign-in and never appear in any DTO, profile or post.

---

## Layout

```
backend/   Spring Boot API
  config/    CORS, JWT-shaped tokens, auth filter, token-bucket rate limiting, worker pool
  domain/    JPA entities + the controlled vocabulary
  repo/      Spring Data repositories
  service/   auth, content, community, knowledge, translation, export, glossary,
             organisation, gaps, notification, oral archive, media, platform
  web/       REST controllers
  seed/      pilot data
frontend/  React + Vite SPA
  lib/       API client, auth context, hooks, labels
  components/ layout, UI primitives, post list, knowledge tile, markdown renderer,
             audio player, voice input, install prompt + offline banner
  pages/     home, explore, communities, post, knowledge, search, profile, moderation,
             gaps, glossary, organisations, oral archive, record, notifications,
             saved, about
  public/    PWA manifest, icons, service worker
docs/      PRD, database schema, MVP feature list, 12-week plan, system architecture
```

---

## API

Base path `/api/v1`. Reads are public; writes need `Authorization: Bearer <token>`.

| Area          | Endpoints                                                                                                                                                              |
| ------------- | ---------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| Auth          | `POST /auth/otp/request`, `POST /auth/otp/verify`, `POST /auth/login`, `GET /auth/me`                                                                          |
| Communities   | `GET /communities`, `GET /communities/{slug}`, `POST /communities/{slug}/membership`                                                                             |
| Posts         | `GET /posts`, `GET /posts/{id}`, `POST /posts`, `POST /posts/{id}/vote`, `POST /posts/{id}/save`, `POST /posts/{id}/follow`                                |
| Comments      | `GET/POST /posts/{id}/comments`, `POST /comments/{id}/vote`                                                                                                        |
| Knowledge     | `GET /knowledge-cards`, `GET /knowledge-cards/{id}`, `GET /knowledge-cards/saved`, `POST /knowledge-cards/from-post/{postId}`, `PATCH /knowledge-cards/{id}` |
| Translation   | `GET /languages`, `GET/POST /knowledge-cards/{id}/translations`, `PATCH /knowledge-cards/translations/{id}`                                                      |
| Export        | `GET /knowledge-cards/{id}/export` (format `md` or `json`)                                                                                                       |
| Glossary      | `GET /glossary`, `POST /glossary`                                                                                                                                  |
| Organisations | `GET /organisations`, `GET /organisations/{slug}`, `GET /profiles/{handle}/organisations`                                                                        |
| Oral archive  | `GET /oral-records`, `GET /oral-records/{id}`, `POST /oral-records`, `PATCH /oral-records/{id}`, `POST /knowledge-cards/from-oral/{recordId}`                |
| Gaps          | `GET /gaps`                                                                                                                                                          |
| Notifications | `GET /notifications`, `GET /notifications/unread-count`, `POST /notifications/{id}/read`, `POST /notifications/read-all`                                       |
| Moderation    | `POST /reports`, `GET /moderation/reports`, `POST /moderation/reports/{id}/resolve`                                                                              |
| Media         | `POST /media`, `GET /media/{id}/status`, `GET /media/{id}`, `GET /media/{id}/thumb`                                                                            |
| Platform      | `GET /stats`, `GET /search`, `GET /tags`, `GET /meta`, `GET /profiles/{handle}`                                                                              |

---

## Design constraints

The interface deliberately has **no box-shadows and no `:hover` rules** — depth comes from
hairline borders and flat fills, and affordance from `:active` and `:focus-visible`, which also
keeps it honest on touch devices. The palette is muted and earth-derived; motion is limited to
short entrances and state transitions, and is disabled under `prefers-reduced-motion`.
Photography is from Unsplash.

---

## Before this goes anywhere public

1. Replace dummy auth with a real SMS OTP provider and revocable, rotating refresh tokens.
2. Move to PostgreSQL, add Flyway migrations, and put media on S3/MinIO behind a CDN.
3. Move rate-limit buckets and notification fan-out to Redis so they hold across instances.
4. Appoint a grievance officer and publish the takedown process (IT Intermediary Rules), and add
   DPDP data access/correction/deletion endpoints.
5. Have an Indian technology/privacy lawyer review it before taking money or launching publicly.
#   k r i s h i c o m m o n s  
 