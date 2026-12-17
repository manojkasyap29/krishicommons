# System Architecture — Krishi Commons (Web MVP)

**Scope:** Website first, run **locally**, then grow into an app on the *same backend*.
**Stack:** **Spring Boot (Java)** backend · **React** frontend · **PostgreSQL** database.
**Capacity target:** comfortably serve **≥100 concurrent users** for the MVP, with a path to scale.
**Status:** architecture v1 · **Date:** 2026-10-23

> This doc is the technical blueprint behind the product docs ([PRD](01-PRD.md), [schema](02-database-schema.md), [features](03-mvp-feature-list.md), [12-week plan](04-12-week-plan.md)). The PostgreSQL schema there carries over unchanged — Spring Boot talks to the same tables.

---

## 1. Design goals & constraints

| Goal | Implication |
|---|---|
| ≥100 concurrent users, MVP | Single backend instance is plenty; design *stateless* so you can add instances later |
| Local-first dev | Everything runs via **Docker Compose** on one machine; no cloud lock-in |
| Same backend serves web **and** future app | Clean REST API + JWT auth; no server-rendered-only coupling |
| Low-bandwidth India users | Compress images/videos on upload; serve derivatives; cache aggressively |
| Trust/safety is core | Auth, RLS-equivalent authorization, rate limiting, moderation from day one |
| Portability to cloud later | Store media behind an **S3-compatible** interface (MinIO locally → S3/Spaces later) |

**"100 concurrent users" in practice:** ~100 people with the site open, but **not** 100 requests in the exact same millisecond. Realistic steady load is maybe **20–60 requests/second** at peak (reads dominate). This is *small* — the risk is not raw throughput but slow endpoints (N+1 queries, synchronous video encoding) blocking threads. The architecture below removes those blockers.

---

## 2. High-level architecture

```
                         ┌─────────────────────────────────────────────┐
   Browser (React SPA)   │                  Backend                     │
  ┌──────────────────┐   │  ┌───────────────────────────────────────┐  │
  │ React + Vite      │  HTTPS │ Spring Boot (REST API, stateless)    │  │
  │ shadcn/Tailwind   │──────► │  - Spring Security + JWT             │  │
  │ TanStack Query    │   │  │  - Controllers → Services → Repos     │  │
  │ PWA shell         │◄──────│  - Bucket4j rate limiting (filter)    │  │
  └──────────────────┘   │  │  - Validation, authorization checks   │  │
          │              │  └───────┬───────────────┬───────────────┘  │
          │ direct GET   │          │               │                  │
          │ (media URLs) │     ┌────▼────┐     ┌────▼─────┐             │
          │              │     │Postgres │     │  Redis   │             │
          │              │     │ (HikariCP)    │ cache +  │             │
          │              │     │ FTS     │     │ rate buckets +        │
          │              │     └─────────┘     │ OTP + sessions-ish    │
          │              │                     └──────────┘             │
          │              │                                              │
          │              │     ┌──────────────────────────────────┐    │
          └──────────────┼────►│ Object storage (MinIO, S3 API)   │    │
            (presigned/   │     │  original + derivatives (img/vid)│    │
             proxied URLs)│     └──────────────────────────────────┘    │
                          │          ▲                                  │
                          │     ┌────┴───────────────────────────┐      │
                          │     │ Media worker (async)            │      │
                          │     │  - Thumbnailator/libvips (img)  │      │
                          │     │  - FFmpeg (video transcode)     │      │
                          │     │  consumes jobs from a queue     │      │
                          │     └────────────────────────────────┘      │
                          └─────────────────────────────────────────────┘
```

**Everything in one `docker-compose.yml` locally:** `backend` (Spring Boot), `web` (React/Nginx or Vite dev), `postgres`, `redis`, `minio`, and a `media-worker`. One command to run the whole system.

### Why these pieces
- **React SPA** (Vite) — single build serves web now and shares the API with the future app.
- **Spring Boot** — one deployable JAR, embedded Tomcat, mature security/validation ecosystem.
- **PostgreSQL** — relational model for posts/tags/communities/knowledge-cards + built-in full-text search for MVP.
- **Redis** — cache hot reads, hold rate-limit buckets, store OTP codes with TTL, and (optionally) a lightweight job queue.
- **MinIO** — S3-compatible object storage locally; swap the endpoint for real S3 later with zero code change.
- **Media worker** — does the heavy, slow work (image/video compression) **off the request thread**.

---

## 3. Backend layering (Spring Boot)

```
com.krishicommons
├─ config        (security, cors, redis, datasource, openapi, rate-limit)
├─ auth          (OTP, JWT issue/verify, refresh, controllers)
├─ user          (profiles, verification, reputation)
├─ community     (communities, membership)
├─ post          (posts, revisions, tags, comments, votes)
├─ knowledge     (knowledge cards, revisions, sources, translations)
├─ media         (upload intake, storage port, derivative metadata)
├─ moderation    (reports, actions, status lifecycle)
├─ search        (FTS queries, filters)
├─ common        (error handling, pagination, DTOs, mappers, auditing)
└─ worker        (async media processing consumer)
```

**Rules:**
- **Controller → Service → Repository**, never skip layers. Controllers do DTO mapping + validation only.
- **DTOs at the boundary** — never serialize JPA entities directly (avoids lazy-loading leaks and over-exposure of fields like phone/location).
- **Flyway** for versioned DB migrations (the schema in `02-database-schema.md` becomes `V1__init.sql`, etc.).
- **Spring Data JPA** for CRUD; drop to **JdbcTemplate / native queries** for FTS, feeds, and aggregates.
- **Stateless**: no HTTP session; identity rides in the JWT. This is what lets you run 1 or N backend instances identically.

---

## 4. Authentication & authorization

### 4.1 Flow (phone-OTP + JWT)
```
1. POST /auth/otp/request {phone}         → generate 6-digit code, store in Redis key otp:{phone} TTL 5m,
                                             send via SMS provider (stub/log locally). Rate-limited hard.
2. POST /auth/otp/verify  {phone, code}   → on match: create/fetch profile,
                                             issue Access JWT (15 min) + Refresh token (30 days).
3. Authnd requests: Authorization: Bearer <access JWT>
4. POST /auth/refresh {refreshToken}      → new access token (rotate refresh token).
5. POST /auth/logout                      → revoke refresh token (delete from store).
```

### 4.2 Tokens
- **Access token:** short-lived JWT (15 min), signed **HS256** (single secret) for MVP — or RS256 if you want the future app to verify without the secret. Claims: `sub` (profileId), `role`, `verificationLevel`, `exp`.
- **Refresh token:** opaque random string, **stored server-side** (Redis or `refresh_tokens` table) so it can be revoked; rotate on every refresh (detect reuse → revoke all).
- **No passwords in MVP** (OTP only) → no password storage risk. If email/password is added later, hash with **BCrypt** (strength 10–12).

### 4.3 Authorization (the "RLS-equivalent")
The earlier schema assumed Postgres RLS (Supabase). With Spring Boot you enforce access **in the service layer** instead:
- **Method security** (`@PreAuthorize`) for coarse checks (role = moderator/admin).
- **Ownership/community checks in services**: can this profile edit this post? is this user a moderator of this community? Centralize in an `AuthorizationService`.
- **Never expose** phone, exact location, or financial fields in any DTO. District-level location only, by default.
- Keep an `@PreAuthorize` + explicit-check belt-and-suspenders approach for moderation and knowledge-card publishing.

### 4.4 Spring Security setup
- Custom `OncePerRequestFilter` to validate the JWT and populate `SecurityContext`.
- Stateless session policy; CSRF disabled for the token API (safe because we use `Authorization` header, not cookies). If you ever store JWT in cookies, re-enable CSRF.
- **CORS**: allow only the React origin(s).
- Global `@ControllerAdvice` for consistent error envelopes (never leak stack traces).

---

## 5. Database design & access

### 5.1 Schema
Use the PostgreSQL schema in [02-database-schema.md](02-database-schema.md) **as-is** — enums, posts/comments/tags, knowledge cards + revisions + sources, moderation, i18n, opportunities, notifications. Managed via **Flyway migrations**.

### 5.2 Connection pooling (critical for the concurrency target)
- **HikariCP** (Spring Boot default). Size the pool with the formula: *connections ≈ a small multiple of CPU cores*, not one-per-user.
  - MVP: `maximum-pool-size = 10–20`. Postgres `max_connections` default 100 easily covers this.
  - **Myth-buster:** 100 concurrent users do **not** need 100 DB connections. Requests grab a connection, run a fast query (<50 ms), and return it. 15 connections can serve hundreds of users if queries are fast.
- Set sane timeouts: `connection-timeout=3s`, `max-lifetime` < Postgres idle timeout.

### 5.3 Query hygiene (the real scalability lever)
- Kill **N+1 queries**: use `JOIN FETCH` / entity graphs / projection DTOs for post lists, comment trees, feeds.
- **Index** foreign keys and filter columns (already specified in the schema: `posts(community_id, created_at)`, GIN on `search_tsv`, `post_tags(tag_id)`, etc.).
- **Paginate everything** — keyset/seek pagination (`WHERE created_at < ? ORDER BY created_at DESC LIMIT 20`) for feeds; avoid `OFFSET` on deep pages.
- **Denormalized counters** (`upvote_count`, `comment_count`, `member_count`) updated via triggers or service logic — never `COUNT(*)` on every list render.

### 5.4 Caching (Redis)
Cache read-heavy, slow-changing data; invalidate on write.
- Community metadata, tag vocabulary, published knowledge cards, hot post detail → `@Cacheable` with short TTLs (30–120 s) + explicit eviction on edit.
- This alone removes most repeated DB hits under 100 users.

---

## 6. Media: storage, upload, and compression

This is the part that breaks naive backends. **Never compress video on the request thread.**

### 6.1 Storage model (S3-compatible from day one)
- Define a **`StoragePort`** interface (`put`, `getUrl`, `delete`) with a **MinIO/S3 implementation**. Local = MinIO; production = S3/DO Spaces — same code.
- Buckets/prefixes: `media/originals/…`, `media/images/{size}/…`, `media/videos/{quality}/…`, `media/posters/…`.
- DB (`media_assets`, `post_media`) stores **keys + metadata** (mime, width/height, duration, status), **not** the bytes.
- Serve media by **direct URL** from object storage (or presigned URLs for private items) so Spring Boot never streams large files through its own threads.

### 6.2 Upload flow (two options)

**Option A — proxied upload (simpler, fine for MVP at 100 users):**
```
1. Client POST /media (multipart) → backend validates (size/type/magic-bytes),
   writes ORIGINAL to object storage, inserts media_assets row (status=processing),
   enqueues a processing job, returns {mediaId, status:processing}.
2. Media worker picks up the job → generates derivatives → updates row (status=ready, dimensions, keys).
3. Client polls GET /media/{id} or gets notified; shows a placeholder until ready.
```

**Option B — presigned direct upload (less backend load; adopt when media grows):**
Client asks backend for a presigned PUT URL, uploads straight to MinIO/S3, then calls `POST /media/{id}/finalize` to trigger processing. Keeps big uploads entirely off the app server.

### 6.3 Validation & safety on intake
- **Hard size limits** (configure `spring.servlet.multipart.max-file-size`, e.g. image 10 MB, video 100 MB) + Nginx/`client_max_body_size`.
- Check **magic bytes**, not just extension/`Content-Type`.
- Reject on type allowlist (jpg/png/webp/heic; mp4/mov/webm).
- Strip EXIF (removes GPS — privacy!) during image processing.
- Generate a random storage key (never trust the client filename).

### 6.4 Image compression pipeline
- Library: **Thumbnailator** or **imgscalr** (pure Java, easy) — or **libvips** (via `jna`/CLI) for speed/memory if volume grows.
- On upload, produce a small set of **derivatives + WebP**:
  - `thumb` (~320px), `medium` (~1024px), `full` (~1600px, capped), all re-encoded to **WebP** (+ JPEG fallback).
  - Target quality ~80; strip metadata.
- Serve responsive images (`srcset`) so phones fetch the smallest adequate size → big bandwidth win for India users.

### 6.5 Video compression pipeline
- Tool: **FFmpeg** (invoked by the media worker, **never** in the controller).
- On upload: transcode to **H.264/AAC MP4** at capped resolution (e.g. 720p) + a lower-bitrate 480p variant; generate a **poster/thumbnail** frame.
- Mark asset `ready` only after transcode; UI shows poster + spinner meanwhile.
- Because this is async + queued, a slow 2-minute encode never blocks other users' requests.

### 6.6 Why async matters for the 100-user target
A synchronous 30-second FFmpeg call would hold a Tomcat worker thread for 30 s. A handful of uploads could exhaust the thread pool and make the whole site hang for everyone. Queuing media work to a separate worker keeps request threads free for fast API calls. For MVP the "queue" can be Redis list / Spring `@Async` + a bounded `ThreadPoolTaskExecutor`; graduate to RabbitMQ/SQS only if needed.

---

## 7. Rate limiting & throttling

Protects against spam, abuse, scrapers, and accidental hammering — a **trust/safety P0**.

### 7.1 Library & placement
- **Bucket4j** with **Redis** backing (so limits hold across restarts / future multi-instance). In-memory Bucket4j is fine if you stay single-instance locally.
- Apply as a **servlet filter / interceptor** early in the chain, keyed by:
  - **Per-user** (JWT `sub`) for authenticated endpoints.
  - **Per-IP** for unauthenticated endpoints (OTP, signup, public reads).

### 7.2 Suggested limits (tune during pilot)
| Endpoint class | Limit | Rationale |
|---|---|---|
| `POST /auth/otp/request` | 3 / phone / 15 min, 5 / IP / hour | Stop SMS-bombing & cost abuse |
| `POST /auth/otp/verify` | 5 tries / phone then lockout | Stop code brute-force |
| Content create (post/comment) | ~10 / user / min, burst 3 | Anti-spam; new accounts tighter |
| Media upload | ~5 / user / 10 min | Protect storage + worker |
| Public reads / search | ~60–120 / IP / min | Allow browsing, stop scraping |
| Global per-IP safety net | e.g. 300 / min | Backstop |

### 7.3 Behaviour
- Return **HTTP 429** with `Retry-After` and a clear JSON error.
- Expose `X-RateLimit-Remaining` headers so the React client can back off gracefully.
- **New-account throttle:** stricter posting limits for unverified / low-reputation accounts.
- Add **Cloudflare Turnstile** on signup + post-create (bot defence complements rate limiting).

### 7.4 Thread/concurrency throttling (server capacity)
- Embedded **Tomcat**: default `max-threads=200`, `accept-count=100` — already enough for 100 users *if endpoints are fast*. Keep defaults; don't inflate threads to mask slow queries.
- Set request **timeouts** and **bounded async executors** (media worker pool, e.g. 2–4 threads) so a backlog degrades gracefully instead of OOM-ing.
- Enable **HTTP response compression** (gzip/brotli) for JSON and text.

---

## 8. API design (REST)

- Versioned base path `/api/v1`.
- Resource-oriented, plural nouns: `/communities`, `/posts`, `/posts/{id}/comments`, `/knowledge-cards`, `/media`, `/reports`, `/search`.
- **Pagination**: keyset params (`?cursor=&limit=`) returning `{items, nextCursor}`.
- **Consistent error envelope**: `{error:{code, message, details?}}`; validation errors list field issues.
- **OpenAPI/Swagger** (springdoc) auto-generated → the React team (and future app) code against a contract.
- **Idempotency** on media finalize & vote endpoints (safe retries on flaky mobile networks).

---

## 9. Frontend (React) architecture

- **Vite** + TypeScript + Tailwind + shadcn/ui (matches the UI direction).
- **TanStack Query** for server state (caching, retries, pagination) — pairs perfectly with the cursor API and gives offline-ish resilience.
- **Auth**: store access token in memory + refresh token handling; silent refresh via `/auth/refresh`; attach `Authorization` header via an axios/fetch interceptor that also handles 401→refresh and 429→back-off.
- **i18n**: `react-i18next`, all strings as keys (one Indian language + English at launch).
- **Media**: upload component shows optimistic placeholder, polls/subscribes for `ready`, renders responsive `srcset`.
- **PWA**: add a service worker + manifest once core flows work (installable; cache shell + read-only content).
- Mobile-first, large tap targets, low-bandwidth defaults (lazy-load media, smallest `srcset` first).

---

## 10. Local development setup

`docker-compose.yml` services:
```
backend       Spring Boot (JAR / spring-boot:run), :8080
web           React (Vite dev :5173, or Nginx-served build)
postgres      :5432  (volume for data)
redis         :6379
minio         :9000 (API) / :9001 (console), with buckets auto-created
media-worker  same codebase, worker profile (or a @Profile bean)
```
- **Flyway** runs migrations on backend startup.
- A **seed/bootstrap** command inserts the pilot communities, tag vocabulary, and the hand-made seed posts/knowledge cards from Phase 0.
- `.env` for secrets (JWT secret, MinIO keys, SMS provider stub). SMS provider stubbed to **log OTP to console** in local dev.
- One command: `docker compose up` → whole system runs offline on your machine.

---

## 11. Observability & operations (light for MVP)

- **Spring Boot Actuator** health/metrics; **Micrometer → Prometheus** optional.
- Structured logging (JSON) with a **correlation/request id** per request.
- Basic dashboards for: request latency, 4xx/5xx rate, DB pool usage, media queue depth, rate-limit 429s.
- **Backups**: `pg_dump` on a schedule + object-storage bucket backup (even locally, practise it).
- Error alerting can wait; log aggregation (e.g. Loki) is a nice-to-have.

---

## 12. Capacity plan & scaling path

**MVP (now): one of everything.** A single modest backend instance (2 vCPU / 2–4 GB), one Postgres, one Redis, one MinIO comfortably handles 100 concurrent users — *provided* queries are indexed/paginated and media work is async. Bottleneck order to watch: **slow queries → DB pool exhaustion → blocked threads**; media encoding is isolated so it can't take the site down.

**When you outgrow it (signals: p95 latency rising, pool saturation):**
1. **Vertical**: bigger backend/DB box (cheapest first win).
2. **Read scaling**: Redis cache hit-rate up; Postgres **read replica** for feeds/search.
3. **Horizontal backend**: run N stateless instances behind a load balancer (works because sessions are in JWT, buckets/cache in Redis).
4. **Search**: move Postgres FTS → **Meilisearch/OpenSearch** for typo-tolerant, faceted search.
5. **Media**: presigned direct uploads + **CDN** in front of object storage; dedicated transcode workers / managed service.
6. **Queue**: Redis list → **RabbitMQ/SQS** for durable, retryable media jobs.

None of this is needed for the MVP — but the stateless design + storage port + queued media mean you can take each step without a rewrite.

---

## 13. Security checklist (MVP)

- [ ] HTTPS everywhere (TLS termination at Nginx/LB; self-signed locally).
- [ ] JWT access short-lived + revocable rotating refresh tokens.
- [ ] Authorization checked in services (ownership + moderator/community role), never trusting the client.
- [ ] DTOs never expose phone / exact location / financial fields; district-only location.
- [ ] Strip EXIF/GPS from images; randomized storage keys; magic-byte validation; size limits.
- [ ] Rate limiting + Turnstile on auth, create, upload.
- [ ] Input validation (Bean Validation) + output encoding; parameterized queries only (no string-concatenated SQL).
- [ ] CORS locked to known origins; CSRF handled per token-transport choice.
- [ ] Secrets in env/secret manager, never in the repo.
- [ ] ToU, content policy, grievance-officer contact live (IT Rules); DPDP data-rights (export/delete) endpoints planned.
- [ ] Audit log for moderation actions and knowledge-card edits.

---

## 14. How this maps to the 12-week plan

- **Weeks 3–4 (foundation):** Docker Compose, Postgres + Flyway (schema), Redis, MinIO, Spring Security + OTP/JWT, CORS, OpenAPI, React shell + auth.
- **Weeks 5–7 (core community):** profiles, communities, posting + tags + comments + votes, **media upload + image compression (async worker)**, basic rate limiting.
- **Weeks 8–10 (trust & knowledge):** moderation queue + actions, knowledge cards + versions + sources, Postgres FTS + filters, tighten rate limits, **video transcode**.
- **Weeks 11–12 (pilot):** seed content, load-sanity test (e.g. k6/Gatling simulating ~100 concurrent users), observe latency/queue depth, fix hotspots.
