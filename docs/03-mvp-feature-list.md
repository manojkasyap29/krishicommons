# MVP Feature List — Krishi Commons

Priority key: **P0** = must ship for MVP (the core loop) · **P1** = ship if time allows in 12 weeks · **P2** = explicitly deferred (backlog).

The MVP must prove **one loop**:
> **Post → Discuss → Convert to Knowledge Card → Search & Reuse**, inside one region / one language / 2–3 communities, with evidence labels and working moderation.

If a feature doesn't serve that loop or basic trust/safety, it is P2.

---

## A. Accounts, identity & trust

| # | Feature | Priority | Notes |
|---|---|---|---|
| A1 | Phone-OTP sign up / sign in | **P0** | Supabase Auth. No Aadhaar in MVP. |
| A2 | Onboarding: role + state/district + primary language | **P0** | Minimal; district-level location only. |
| A3 | Contributor profile (handle/pseudonym, bio, interests, role) | **P0** | Persistent identity; pseudonyms allowed. |
| A4 | Verification states (unverified → phone_verified) | **P0** | Org/document verification UI = P1. |
| A5 | Contribution history on profile | **P0** | Posts, answers, cards authored. |
| A6 | Reputation score (derived from reputation_events) | **P1** | Start simple; display later. |
| A7 | Organisation / FPO pages + member linking | **P2** | Backlog. |
| A8 | Document-verified / org-verified badges | **P2** | Backlog. |

## B. Communities

| # | Feature | Priority | Notes |
|---|---|---|---|
| B1 | Seeded communities for one region (2–3 domains) | **P0** | e.g., Home Growing, Floriculture, Fisheries/Dairy. |
| B2 | Join / leave / follow communities | **P0** | |
| B3 | Layered communities (domain/geography/crop/profession) | **P0** | Data model supports hierarchy; seed a shallow tree. |
| B4 | User-created communities (with approval) | **P1** | Gate to avoid fragmentation early. |
| B5 | Per-community rules page | **P0** | Trust/safety baseline. |

## C. Structured posting

| # | Feature | Priority | Notes |
|---|---|---|---|
| C1 | Create post with **required post type** | **P0** | question / field_note / how_to / experiment / local_practice / opportunity / research_summary / alert. |
| C2 | Per-type light templates | **P0** | e.g., how-to → materials, steps, cost, outcome. |
| C3 | Markdown body + image upload | **P0** | Supabase Storage; compress images. |
| C4 | Edit / delete own post (with revision history) | **P0** | `post_revisions`. |
| C5 | Evidence label selector on post | **P0** | field_experience default; mods can upgrade. |
| C6 | Local-context fields (season, observed_on) | **P0** | Promoted columns for filtering. |
| C7 | Voice-to-text posting | **P2** | High value, deferred. |
| C8 | Opportunity structured metadata | **P1** | `opportunity_details`. |

## D. Tagging & local context

| # | Feature | Priority | Notes |
|---|---|---|---|
| D1 | Multi-axis tags (domain, crop/species, location, season, method, language) | **P0** | The context spine. |
| D2 | Tag autocomplete from controlled vocabulary | **P0** | Prevent tag sprawl. |
| D3 | Suggest-new-tag → moderator approval | **P1** | |
| D4 | Local terminology dictionary (regional crop/pest/tool names) | **P2** | Backlog. |

## E. Discussion & engagement

| # | Feature | Priority | Notes |
|---|---|---|---|
| E1 | Nested comments | **P0** | `parent_comment_id`. |
| E2 | "Useful" upvote (post & comment) | **P0** | Not a popularity-truth ranking. |
| E3 | Save / bookmark | **P0** | |
| E4 | Follow a post (notify on replies) | **P1** | |
| E5 | Structured reactions ("I tried this", "Worked in my region", "Needs verification") | **P1** | Differentiator vs. raw upvotes. |
| E6 | Report content | **P0** | Safety baseline. |
| E7 | Block user | **P1** | |
| E8 | In-app notifications | **P1** | Start minimal (replies). |

## F. Knowledge layer (differentiator)

| # | Feature | Priority | Notes |
|---|---|---|---|
| F1 | "Convert thread → knowledge card" (mod/trusted) | **P0** | Core differentiator. |
| F2 | Knowledge card: structured fields + applicability | **P0** | state/district/climate/season/crop. |
| F3 | Card sources (link internal threads + external URLs) | **P0** | Citations/lineage. |
| F4 | Card version history | **P0** | `knowledge_card_revisions`. |
| F5 | Card status workflow (draft → under_review → published) | **P0** | |
| F6 | Knowledge lineage view (field note → discussion → card) | **P1** | |
| F7 | Card translations (community-contributed) | **P2** | After one-language proof. |
| F8 | "Knowledge to review" queue | **P1** | Surfaces cards/threads needing review. |

## G. Search & discovery

| # | Feature | Priority | Notes |
|---|---|---|---|
| G1 | Search posts + knowledge cards (Postgres FTS) | **P0** | title/body/tags. |
| G2 | Filter by tag / community / post type / evidence level | **P0** | |
| G3 | Intent-style search ("marigold growing in Karnataka") | **P1** | FTS + tag matching. |
| G4 | Discovery sections: My communities, Unanswered, New near me, Knowledge to review | **P1** | Replaces endless feed. |
| G5 | Meilisearch upgrade (typo-tolerant, faceted) | **P2** | When content grows. |

## H. Moderation & safety

| # | Feature | Priority | Notes |
|---|---|---|---|
| H1 | Report queue per community | **P0** | |
| H2 | Moderator actions (remove/restore/archive/warn) + audit log | **P0** | `moderation_actions`. |
| H3 | Content status lifecycle (published/under_review/removed/archived) | **P0** | |
| H4 | Spam/bot defence on signup + posting (Turnstile) | **P0** | |
| H5 | Terms of Use, content policy, grievance-officer contact | **P0** | IT Rules compliance. |
| H6 | Rate limiting / new-account posting throttle | **P1** | |
| H7 | Sponsored-content labelling framework | **P2** | Only when/if introduced. |

## I. Platform / non-functional

| # | Feature | Priority | Notes |
|---|---|---|---|
| I1 | Mobile-first responsive UI | **P0** | Low-cost Android, 3G. |
| I2 | i18n-ready UI (translation keys) + one Indian language + English | **P0** | No hard-coded UI strings. |
| I3 | Image compression pipeline | **P0** | Bandwidth. |
| I4 | Row-Level Security on all tables | **P0** | Privacy/security core. |
| I5 | PWA installable | **P1** | |
| I6 | Offline reading (followed communities, saved items) | **P2** | |
| I7 | Public knowledge export (JSON/Markdown) | **P2** | Open-future commitment. |
| I8 | Analytics (PostHog/Plausible) | **P1** | Measure the loop, not vanity. |

---

## MVP cut line (what actually ships in 12 weeks)

**Ships (all P0 + selected P1):**
Phone-OTP auth · onboarding · profiles + contribution history · phone-verified state · seeded layered communities + join/follow + rules · structured posts (all types) with templates, images, revisions, evidence labels, local-context fields · multi-axis tagging with autocomplete · nested comments · useful-votes · save · report · **knowledge cards with sources + versions + status workflow** · Postgres search + filters · per-community moderation queue + audit + content lifecycle · Turnstile · ToU/grievance · mobile-first i18n-ready UI · RLS.

**Deferred (P2 backlog, add one at a time after pilot proof):**
Voice-to-text · org/FPO pages · document verification · card translations · knowledge lineage UI · Meilisearch · full offline PWA · knowledge export · local terminology dictionary · oral knowledge archive · seasonal journals · knowledge-gaps board · native mobile app.

---

## What actually shipped in the build

The working build in [`backend/`](../backend) and [`frontend/`](../frontend) covers **every P0**
above, plus the P1 and P2 items below. See the [root README](../README.md) to run it.

**P1 shipped:** reputation score (A6) · per-community rules (B5) · opportunity metadata (C8) ·
follow a post with notifications (E4) · structured reactions (E5) · in-app notifications (E8) ·
knowledge lineage view (F6) · "knowledge to review" queue (F8, as part of the gaps board) ·
intent-style search (G3) · discovery sections (G4) · new-account throttle (H6) · installable
PWA (I5).

**P2 shipped early**, because each one serves the mission directly rather than merely adding
surface area:

| Feature | Why it was pulled forward |
|---|---|
| Card translations | A commons for India that only works in English is not serving the people whose knowledge it holds. A translator cannot review their own work — a second speaker must. |
| Local terminology dictionary | Search only works if the words match. Without the village name, the rest of the platform is unreachable to the person who needs it. |
| Knowledge export (Markdown/JSON) | The "open future" principle stops being a claim once the knowledge can actually leave. Only published cards export, so caveats travel with the content. |
| Organisation / FPO pages | Makes verification social rather than bureaucratic, which avoids collecting documents the PRD says we should not hold. |
| Voice-to-text posting | Much of the knowledge worth preserving belongs to people who will not type paragraphs in their own script. |
| Offline reading (PWA) | Connectivity in the target districts is intermittent; a saved card must survive the walk to the field. |
| Knowledge-gaps board | Not in the original backlog. Being honest about what is missing is what turns a passive archive into something a community maintains. |
| Oral knowledge archive | The single most mission-aligned item in the backlog. The people holding the deepest knowledge are exactly the ones who will never type a post, and the knowledge is disappearing on a human timescale. Consent is modelled explicitly because publishing a person is not the same as publishing a post. |

**Still deferred:** Meilisearch · seasonal field journals · document verification ·
user-created communities · block user · analytics · native mobile app.
