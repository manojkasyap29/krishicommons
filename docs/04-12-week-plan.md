# 12-Week Website Development Plan — Krishi Commons

**Goal of these 12 weeks:** ship a web MVP (responsive → PWA) that proves the core loop —
**Post → Discuss → Convert to Knowledge Card → Search & Reuse** — with a real, seeded community of ~50–100 people in **one district, one language, 2–3 communities**, with working moderation and evidence labels.

**Tech stack (confirmed from the discussion):** Next.js + TypeScript · Tailwind CSS + shadcn/ui · Supabase (PostgreSQL + Auth/OTP + Storage + RLS) · Postgres full-text search · Cloudflare Turnstile · Vercel (web) + Supabase (backend) · GitHub · PostHog/Plausible (analytics, light).

> Assumes a solo/early builder. If working alone, treat weekly outputs as targets, not guarantees — the pilot (weeks 11–12) is the hard deadline that matters.

---

## Phase 0 — Validate before coding (Weeks 1–2)

**You are not writing app code yet.** You are de-risking the hardest part: whether people will contribute and return.

**Week 1 — Mission, audience, interviews**
- Write a one-page mission + draft community rules + "What this is NOT".
- Lock the launch wedge: one district, one language, 2–3 communities.
- Interview 15–20 people across different agri roles (practitioner, home grower, student/KVK, FPO). Ask what they wish they'd known, where they get stuck, what they'd document.
- Identify 3–5 potential moderators (FPO contact, ag-college student, experienced grower).

**Week 2 — Seed the knowledge by hand**
- Draft 10 example posts (across post types) and **5 hand-made knowledge cards** in a doc/spreadsheet — this validates the card format and becomes launch seed content.
- Define the controlled tag vocabulary (domain/crop/location/season/method) for your region.
- Decide the first language and get a bilingual helper lined up for UI strings.

**Exit check:** You have real people who said they'd contribute, a validated card template, and seed content ready to paste in later.

---

## Phase 1 — Design & foundation (Weeks 3–4)

**Week 3 — Wireframes + project setup**
- Mobile-first wireframes: Home/discovery, Community page, Create post, Post + discussion, Search, Profile, Knowledge card, Moderator queue.
- Repo + CI: Next.js + TypeScript + Tailwind + shadcn/ui; GitHub; Vercel preview deploys.
- Supabase project; environment config; auth (phone OTP) working end to end on a throwaway screen.

**Week 4 — Schema + auth + skeleton**
- Implement DB schema + enums from `02-database-schema.md` as migrations. **Enable RLS on every table** with baseline policies.
- Seed `languages`, seed communities, and the tag vocabulary.
- App shell: layout, nav, i18n scaffolding (translation keys, no hard-coded strings), auth guard, profile bootstrap on first login.

**Exit check:** A user can sign in via OTP, land in an app shell, and see seeded communities. All tables have RLS.

---

## Phase 2 — Core community (Weeks 5–7)

**Week 5 — Profiles & communities**
- Onboarding (role, district, language) → profile creation.
- Profile view + edit; contribution history (empty states fine).
- Community list / detail / join / follow; rules page.

**Week 6 — Structured posting & tags**
- Create post with required type + per-type templates; markdown body; image upload (compressed) to Storage.
- Evidence-label selector; local-context fields (season, observed_on).
- Multi-axis tagging with autocomplete from controlled vocabulary.
- Edit/delete with `post_revisions`.

**Week 7 — Discussion & engagement**
- Post detail + nested comments.
- "Useful" votes (post/comment); save/bookmark.
- Report content (writes to `reports`).
- Turnstile on signup + post create.
- **Private alpha test with 20–30 invited users.**

**Exit check:** Invited users can join communities, create structured/tagged posts with images, comment, vote, save, and report. This is a working (if bare) forum.

---

## Phase 3 — Trust & knowledge layer (Weeks 8–10)

**Week 8 — Moderation**
- Per-community moderator role + report queue.
- Moderator actions (remove/restore/archive/warn) with audit log (`moderation_actions`).
- Content status lifecycle wired through the UI (published/under_review/removed/archived).
- Publish Terms of Use, content policy, and grievance-officer contact.

**Week 9 — Knowledge cards (the differentiator)**
- "Convert thread → knowledge card" flow for mods/trusted users.
- Card editor: structured fields + applicability (state/district/climate/season/crop) + evidence level.
- Card sources (link internal posts/comments + external URLs); card tags.
- Card status workflow (draft → under_review → published) + version history (`knowledge_card_revisions`).

**Week 10 — Search & discovery**
- Postgres full-text search over posts + cards; filters by tag/community/type/evidence level.
- Discovery sections: My communities, Unanswered questions, New near me, Knowledge to review.
- Analytics events for the loop (post created, reply, card created, search→click).

**Exit check:** A real thread can be turned into a cited, versioned, searchable knowledge card — the whole loop runs end to end.

---

## Phase 4 — Pilot & measure (Weeks 11–12)

**Week 11 — Seed + soft launch**
- Paste in the Week-2 seed content (10 posts + 5 cards); onboard the pre-identified moderators.
- Open to the closed/local community of 50–100 real users (via FPO / ag college / local group).
- Daily smoke-watching: broken flows, confusing steps, spam.

**Week 12 — Run, observe, decide**
- Weekly feedback calls / in-person sessions.
- Track the pilot metrics: posts/week, % questions with helpful replies, repeat contributors, **threads → knowledge cards**, search success rate, moderation workload.
- Write a go/no-go + next-phase note based on *contribution and return*, not signups.

**Exit check (the real one):** Did ~100 real people create discussions that reliably became useful, searchable knowledge? If yes, proceed to Phase 5.

---

## Phase 5 — Only after proof (post-week-12 backlog)

Add **one at a time**, each justified by pilot learnings:
multi-language interface + translation workflow · voice-to-text posting · opportunity/events board · organisation/FPO pages · contributor badges + org/doc verification · Meilisearch · full offline PWA · public knowledge export · oral knowledge archive · seasonal field journals · knowledge-gaps board · local terminology dictionary · **native mobile app** (same backend).

---

## Dependencies & critical path

```
Schema + RLS (W4) ─┬─> Posting (W6) ─> Discussion (W7) ─> Knowledge cards (W9) ─> Search (W10) ─> Pilot (W11–12)
                   └─> Communities (W5) ───────────────────────────────────────┘
Moderation (W8) must land before opening to 50–100 users (W11).
Seed content + moderators (W1–2) feed directly into the pilot (W11).
```

## Scope discipline (keep the 12 weeks real)

- If a week slips, **cut P1 features before P0** (see `03-mvp-feature-list.md`). Never cut RLS, moderation, report/block, or evidence labels — those are trust-critical.
- Resist: payments, AI diagnosis, native app, voice, multi-language UI, org pages — all P2.
- The knowledge-card conversion flow (W9) is the one feature you must not drop; it is the entire reason this isn't "just a forum."

## Definition of Done for the MVP

1. A new user signs in by phone OTP, picks role/district/language.
2. Joins a seeded community and reads its rules.
3. Creates a typed, tagged, image-bearing post with an evidence label.
4. Others comment, vote "useful", save, and can report.
5. A moderator handles reports and converts a strong thread into a **cited, versioned, published knowledge card**.
6. Any user searches and finds that card by intent/tags, filtered by local context.
7. Everything is behind RLS; ToU + grievance contact are live; district-only location is enforced.
