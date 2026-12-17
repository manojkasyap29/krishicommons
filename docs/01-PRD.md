# Product Requirements Document — Krishi Commons (working name)

> India's open, community-built **knowledge commons** for agriculture and allied livelihoods.
> A Reddit-style discussion layer that turns good conversations into **structured, cited, versioned knowledge** preserved for future generations.

**Status:** MVP definition · **Doc version:** 1.0 · **Date:** 2026-10-23
**Platform (V1):** Responsive website → installable PWA. Native mobile app comes later on the same backend.

---

## 1. Problem & Why This Exists

Practical agricultural knowledge in India is **real but scattered and perishable**. It lives in WhatsApp groups, middlemen, individual memory, Facebook posts, and informal local networks. It is:

- **Not searchable** — a good answer from last season is gone in two weeks.
- **Not local-context aware** — advice that works in Kerala fails in Rajasthan; most content ignores district, season, climate, crop/species.
- **Not trust-labelled** — personal experience, folklore, product marketing, and research all look the same.
- **Not preserved** — traditional and practitioner knowledge is lost across generations.

Existing players solve *pieces* but not the whole:

| Platform | What it is | The gap vs. this vision |
|---|---|---|
| Krishify | Farmer communities, crop/geo groups, advisory + commerce | Farmer/agribusiness-facing; not a lasting, cross-sector knowledge commons |
| AgroStar | Community + advice + input commerce | Commerce/advisory-led, not a public knowledge archive |
| Kisan Sarathi | Govt expert/KVK advisory, schemes, weather | Govt advisory, not peer-led structured discussion |
| aAQUA / Agropedia | Multilingual Q&A / knowledge portal | Older model; not a modern multi-role community + documented knowledge system |

**Our wedge = the intersection of three things that currently exist only separately:**

```
Community discussion   +   Structured knowledge   +   Indian local context
   (Reddit-style)            (Wikipedia-style)       (language, district, crop,
                                                      season, livelihood)
```

## 2. What This Is NOT

To stay disciplined, V1 explicitly is **not**:

- A farming-advice/chatbot app that tells a user "what to do today."
- A generic social network (Instagram/Facebook) optimized for an endless entertainment feed.
- A marketplace / e-commerce / payments platform.
- An AI crop-disease-diagnosis product.
- A short-video feed.

We are building a **knowledge network**, not a content feed. Popularity is never treated as truth.

## 3. Vision & Mission

**Mission:** Preserve practical agricultural knowledge, connect everyone who works with land, water, and food, and make that knowledge searchable and reusable across generations and languages.

**Long-term moat (not the code):**
- A structured archive of local, dated, place-tagged agricultural experience.
- Multilingual content with a translation lineage.
- Visible evidence levels and source history.
- A community of credible contributors and moderators.
- An exportable/citable open-knowledge layer.

## 4. Scope of Domains (data model must support all; V1 seeds only a few)

Field crops · horticulture · floriculture · fisheries / marine / aquaculture · dairy · poultry · livestock · beekeeping · sericulture · forestry · soil · water · irrigation · climate resilience · agri labour · machinery · logistics · storage · processing · home/terrace gardening · organic farming · students/teachers/researchers/KVK.

**Roles:** farmer, farm labourer, fisher, aquaculture worker, nursery/flower grower, home grower, student, teacher, scientist, KVK staff, FPO/co-operative, NGO, startup, buyer, technician, machinery owner — and anyone seriously interested in learning or contributing.

## 5. Target Users (personas)

1. **Practitioner (farmer / fisher / grower):** asks questions, documents field notes, preserves local practice. Low-to-medium digital literacy; mobile-first; prefers their own language and voice input.
2. **Home/terrace grower:** urban/semi-urban, learning, documents a small garden, swaps seeds/tools.
3. **Student / researcher / KVK staff:** answers questions, summarizes research, helps review knowledge cards, moderates.
4. **FPO / co-operative / NGO:** verifies members, posts local practices, seeds communities, acts as trusted anchor.
5. **Moderator:** a trusted community member who curates, labels evidence, and converts threads to knowledge cards.

## 6. Guiding Principles (product commitments)

1. **Discussion must become knowledge.** A helpful thread should be convertible into a reusable, editable, cited knowledge card — not buried.
2. **Local context is mandatory.** Every knowledge-bearing post is taggable by domain, crop/species, location, season, method, language, and date.
3. **Experience ≠ science, and the UI must show it.** Explicit evidence labels: *Field experience · Community-confirmed · Expert-reviewed · Research/official source.*
4. **No pay-to-rank, no hidden promotion.** Any sponsorship is clearly labelled. Trust dies the moment brands can buy visibility in crop discussions.
5. **Open future.** Public, non-private knowledge should be citable, shareable, and exportable, subject to contributor consent and privacy.
6. **Privacy by default.** District-level location only; exact farm location, phone, land/Aadhaar/financial data are private and opt-in. DPDP-aligned.
7. **Moderation and trust are core V1 features**, not later additions.

## 7. The Three Layers (product architecture)

```
┌─ Community layer ─ questions, field notes, local discussions, opportunities
├─ Trust layer ───── profiles, reputation, verification states, moderation, source labels
└─ Knowledge layer ─ structured, searchable, versioned knowledge cards built from good threads
```

The **knowledge layer is the differentiator**. If the loop "post → discuss → convert to knowledge card → search/reuse" works with real users, everything else can follow.

## 8. Core Concepts

### 8.1 Communities (layered, multi-axis)
Hierarchical and multi-typed: `domain` (Crops → Rice), `geography` (Karnataka → Kolar), `crop/species`, and `profession`. A user follows many communities. A post lives in one home community but carries many tags.

### 8.2 Structured post types (not "post anything")
`question · field_note · how_to · experiment · local_practice · opportunity · research_summary · alert`. Each type has a light template (e.g., how-to asks for materials, steps, cost, outcome).

### 8.3 Tagging (the local-context spine)
Every knowledge-bearing post supports tags across categories: **domain, crop/species, location, season, method/practice, language, year/date.** Tags power search and knowledge-card aggregation.

### 8.4 Evidence levels
A visible label on posts and cards: `field_experience | community_confirmed | expert_reviewed | research_backed`. Never auto-promote by upvotes.

### 8.5 Knowledge cards (signature feature)
A moderator/trusted contributor converts a high-quality thread into a structured, **versioned** card: title, summary, applicability (location/climate/season), crop/species, method/steps, evidence level, linked source discussions + external sources, last-reviewed date, and full version history (knowledge lineage: field note → discussion → reviewed card).

### 8.6 Reputation & verification
Pseudonyms allowed, but **persistent** contribution history. Verification states: `unverified → phone_verified → organisation_verified → document_verified`. Reputation is earned from helpful, accepted, properly-sourced contributions — not follower counts.

### 8.7 Moderation
Per-community moderators, a report queue, content status (`published | under_review | removed | archived`), and audited moderation actions. Strict controls on spam, fraud/scams, impersonation, and political/communal content.

## 9. Functional Requirements (MVP)

See `03-mvp-feature-list.md` for the itemized, prioritized list. Summary of MVP must-haves:

- Phone-OTP auth; role + district + language on onboarding.
- Contributor profile with interests/expertise, verification state, reputation, contribution history.
- Create/join/follow communities (seeded set for one region).
- Create/edit/delete **structured** posts with images and (later) voice-to-text.
- Multi-axis tagging.
- Nested comments; upvote (useful) / save / follow post / report.
- Evidence labels on posts.
- **Convert thread → knowledge card** with sources + version history.
- Search by intent across titles, bodies, tags.
- Report/block + per-community moderation queue.
- Mobile-first responsive UI, i18n-ready (one Indian language + English at launch).

## 10. Non-Functional Requirements

- **Performance:** usable on low-cost Android over 3G; first meaningful content < 3s on a mid-range phone; aggressive image compression.
- **Offline/PWA:** installable; cached reading of followed communities and saved items (Phase 5 for full offline).
- **i18n from day one:** all UI strings as translation keys; content carries a language field; translation workflow for knowledge cards.
- **Security:** Row-Level Security on every table; phone numbers and precise location never public by default; signup/post protected by bot/spam defence (e.g., Cloudflare Turnstile).
- **Accessibility:** large tap targets, high contrast, voice input path planned, low-literacy-friendly flows.
- **Auditability:** moderation actions and knowledge-card edits are versioned and attributable.
- **Data portability:** public knowledge exportable (JSON/Markdown) with attribution.

## 11. Legal & Compliance (India)

Building this is legal. Build compliant from day one:

- **DPDP (2023/Rules 2025):** collect only necessary data, clear purpose, consent, and rights to access/correct/delete. Approximate (district) location by default.
- **IT Intermediary Rules:** Terms of Use, content policy, report/block controls, takedown process for unlawful/impersonating/abusive content; **publish a grievance officer** contact.
- **Verification honesty:** badges must be accurate ("phone verified", "FPO verified") — never imply government approval unless real.
- **No crop-advice liability posture:** platform hosts community knowledge with evidence labels; it does not issue official agronomic advice or guarantee yields.
- **Before public launch / taking money:** short review by an Indian tech/privacy lawyer.

## 12. Success Metrics (pilot, not downloads)

Prove one thing first: *Can ~100 real people create discussions that reliably become useful, searchable knowledge?*

- Posts created / week; % of questions getting a helpful reply.
- **Repeat contributors** (7/30-day return).
- **Useful threads converted to knowledge cards** (the key metric).
- Search success rate (searches that end in a click/answer).
- Knowledge-card reuse (views/cites of cards over time).
- Spam/moderation workload per 100 posts (must stay low).
- Qualitative: do contributors trust the evidence labels?

## 13. Differentiation vs. Reddit (design stance)

| Avoid (Reddit default) | Build instead |
|---|---|
| Endless home feed | "My communities", "New near me", "Unanswered", "Knowledge to review" |
| Popularity = truth | Evidence labels, sources, corrections, expert/community review |
| Anonymous throwaway posting | Optional pseudonyms + persistent reputation |
| Generic subreddits | Communities **plus** crop/region/season/occupation tags |
| Posts lost to history | Convert valuable threads into versioned knowledge cards |
| Ad-heavy social | Strictly labelled sponsors; no hidden promotion |
| Just reactions | "Useful", "I tried this", "Worked in my region", "Needs verification" |

## 14. Beyond V1 (backlog, add one at a time only after proof)

Oral knowledge archive (voice stories → transcribe/translate/tag) · seasonal field journals (full crop/fishery/dairy cycle) · "Show me the evidence" view · knowledge-gaps board (many questions, no verified local answer) · local terminology dictionary (regional names for crops/pests/tools/fish) · translation contribution system · open-data export policy · FPO/organisation pages · contributor badges · Meilisearch upgrade · full offline PWA · native app.

## 15. Key Risks & Mitigations

| Risk | Mitigation |
|---|---|
| Empty-network / cold start | Launch **one district, one language, 2–3 communities**; seed real profiles/content offline via an FPO or ag college before launch |
| Misinformation / unsafe advice | Evidence labels, corrections, expert review, clear "experience ≠ science" framing |
| Spam / product promotion / scams | Report/block, moderation queue, Turnstile, no hidden ads, verification states |
| Low digital literacy | Mobile-first, voice input path, local language, minimal onboarding |
| Moderator burnout | Per-community mods, good queue tooling, reputation-gated privileges |
| Scope creep | Hard "What This Is NOT" (§2); backlog gated behind pilot proof |

## 16. Launch Wedge

Do **not** launch "for all farmers in India." Launch as, e.g.:
> "The knowledge commons for *[floriculture growers / home food growers / small dairy / coastal aquaculture]* in *[one district]*, in *[one language]*."

Seed it with real people and ~10 strong posts + ~5 hand-made knowledge cards before opening it.
