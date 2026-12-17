# Krishi Commons — MVP Design Docs

> A working build of this design now lives in [`backend/`](../backend) and [`frontend/`](../frontend).
> See the [root README](../README.md) for how to run it.

> India's open, community-built **knowledge commons** for agriculture and allied livelihoods.
> A Reddit-style discussion layer that turns good threads into **structured, cited, versioned knowledge cards** — preserved and searchable across languages and generations.

These are **design/planning docs only** — no product code is built here. Working name: *Krishi Commons* (alternatives: AgriCommons, Bhoomi Network).

## Contents

1. [Product Requirements Document](01-PRD.md) — problem, vision, scope, personas, principles, the 3 layers, functional/non-functional requirements, legal (India), metrics, risks.
2. [Database Schema](02-database-schema.md) — PostgreSQL/Supabase DDL: identity & trust, communities, posts/comments, tags, engagement, media, **knowledge layer**, i18n, moderation, opportunities, notifications, RLS notes.
3. [MVP Feature List](03-mvp-feature-list.md) — prioritized (P0/P1/P2) with a clear 12-week cut line.
4. [12-Week Development Plan](04-12-week-plan.md) — Phase 0 validate → foundation → core community → trust & knowledge → pilot.
5. [System Architecture](05-system-architecture.md) — technical blueprint for the **web MVP**: Spring Boot + React + PostgreSQL, run locally via Docker Compose, built to serve ≥100 concurrent users. Covers auth (phone-OTP + JWT), DB access & pooling, media storage + async image/video compression, rate limiting/throttling, caching, API design, and the scaling path.

## The one idea that matters

Everything serves a single loop:

```
Post  →  Discuss  →  Convert to Knowledge Card  →  Search & Reuse
```

…tagged by **local context** (domain, crop/species, district, season, method, language, date) and marked with **evidence labels** (field experience · community-confirmed · expert-reviewed · research-backed). Popularity is never treated as truth.

## Launch discipline

- **One district, one language, 2–3 communities** first — not "all India".
- Seed real people + ~10 posts + ~5 hand-made cards before opening.
- Prove: *can ~100 real people turn discussions into useful, searchable knowledge?*
- Deferred (P2): payments, AI diagnosis, voice, native app, org pages, multi-language UI, export.

## Stack (web MVP — see [05](05-system-architecture.md))

**Spring Boot (Java)** backend · **React** (Vite + Tailwind + shadcn/ui) frontend · **PostgreSQL** · **Redis** (cache, rate-limit buckets, OTP) · **MinIO** (S3-compatible media) · async **media worker** (Thumbnailator/libvips for images, FFmpeg for video) · Postgres FTS (→ Meilisearch later) · Cloudflare Turnstile · **Docker Compose** for local dev · GitHub.

> Earlier product docs referenced a Next.js + Supabase stack as one option; the build stack is now Spring Boot + React + Postgres. The PostgreSQL schema in [02](02-database-schema.md) is stack-agnostic and carries over (Supabase RLS → authorization enforced in the Spring service layer).
