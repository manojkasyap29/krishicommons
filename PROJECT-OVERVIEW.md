# Krishi Commons — Project Overview

A plain-language guide to everything built so far. No jargon where it can be helped.

---

## 1. What this is, in one line

**A website where anyone connected to Indian agriculture can ask questions, share what
worked on their land, and — the important part — turn those conversations into lasting,
trustworthy knowledge that the next person can actually find and use.**

Think of it as **Reddit + Wikipedia, built only for farming and everything around it**
(fishing, dairy, flowers, soil, home gardening, and so on), and designed for Indian
conditions and Indian languages.

---

## 2. The problem it solves

Right now, useful farming knowledge in India is everywhere and nowhere:

- It lives in WhatsApp groups and disappears in two weeks.
- It's in one old farmer's head and is lost when they pass away.
- Advice that works in Kerala gets copied to Rajasthan, where it fails.
- You can't tell if a tip is a proven fact, one person's lucky result, or a hidden advert.

Krishi Commons fixes each of these on purpose. That's the whole point of the design.

---

## 3. The one idea that ties it all together

Everything in the app serves a single loop:

```
   Someone posts  →  People discuss  →  A moderator distils it into a
   a question or                        "knowledge card" (clean, cited, lasting)
   a field note                                    │
        ▲                                          ▼
        └──────── and it becomes searchable, reusable, translatable forever
```

A normal forum stops at "people discuss." Here, the good discussions get **promoted into
permanent reference pages** instead of scrolling away. That is the feature that makes this
different from every other farming app.

---

## 4. How to run it (quick version)

You need **Java 17**, **Maven**, and **Node.js** installed.

Open two terminals:

```bash
# Terminal 1 — the backend (the engine), runs on port 8080
cd backend
mvn spring-boot:run
```

```bash
# Terminal 2 — the website, runs on port 5173
cd frontend
npm install
npm run dev
```

Then open **http://localhost:5173** in a browser.

**Signing in:** It's a demo, so login is fake on purpose — type *any* name or number and
*any* code, and you're in. The sign-in page also offers ready-made characters (a KVK
scientist, a Kolar farmer, a home grower, a fisher) so you can instantly see what each kind
of user can do. Start as **Dr. Anita Sharma** to get the moderator powers.

The sample data refills every time the backend starts: 10 contributors, 11 communities, 12
discussions, 5 knowledge cards, 19 local terms, 4 organisations, 3 translations, and 3
recorded oral accounts.

---

## 5. Every feature, explained simply

### A. Posting and discussing

- **No blank "write anything" box.** When you post, you first pick *what kind* of post it
  is: a Question, a Field note (what happened on my land), a How-to, an Experiment, a Local
  practice, an Opportunity (jobs/machinery), a Research summary, or an Alert. Each type gives
  you a little template so you fill in the useful details.
- **Comments and replies** with nesting, like any forum.
- **A "useful" vote** (one up-arrow, no downvote — explained in section 7).
- **Signals** richer than a vote: you can mark a reply as *"I tried this"*, *"Worked in my
  region"*, or *"Needs verification"*.

### B. Evidence labels (the trust system)

Every post and knowledge card wears one of four honest labels, so nobody mistakes a guess
for a fact:

| Label | Means |
|---|---|
| **Field experience** | One person's own result. Valuable, but not a general rule. |
| **Community confirmed** | Several people report the same thing in similar conditions. |
| **Expert reviewed** | Checked by a verified scientist or KVK staff member. |
| **Research backed** | Supported by published research or an official source. |

**Popularity never changes a label.** A post with 500 votes is still "field experience" if
that's all the evidence is. Only evidence moves the label.

### C. Local context tags

Every post is tagged by **domain, crop/species, place (district), season, and method**.
This is why the site works: advice is always attached to *where and when* it applies, so you
can filter to your own conditions instead of trusting a one-size-fits-all tip.

### D. Communities

Organised in overlapping layers, not one rigid tree:
- **By domain** — Field crops, Horticulture, Fisheries, Dairy & livestock, Soil & water,
  Home growing, etc.
- **By place** — Karnataka, Kolar, Coastal Kerala…
- **By occupation** — Work, machinery & training.

A post lives in one community but carries tags that reach across all the others.

### E. Knowledge cards (the heart of the project)

When a discussion proves genuinely useful, a moderator clicks **"Distil into a knowledge
card."** That creates a clean reference page that:
- States **exactly where and when it applies** (states, districts, climate, season).
- Carries an **evidence label**.
- **Cites its sources** — the original discussion stays linked, so you can always trace a
  claim back to the person who said it.
- Keeps a **full version history** ("knowledge lineage") — every edit, with a note on what
  changed and why.
- Cannot be **published without at least one source**. No sourceless "facts."

### F. The oral knowledge archive

For the deepest knowledge, held by people who will never type a post — an 80-year-old who
has read the same sky over the same field for fifty years.

- **Record straight from the browser** (or upload audio). No app, no equipment — a grandchild
  with a phone can capture an elder in the field.
- **The speaker is credited as the owner of the knowledge**; whoever recorded it is credited
  only for recording. If it later becomes a knowledge card, the card names the *speaker*.
- **Consent is built in, not assumed.** Recording and publishing a real person is serious, so
  each account stores who confirmed the person agreed and what they were told. It **cannot be
  published without that consent recorded.**
- **A written transcript is required** before publishing — audio alone can't be searched,
  translated, or quoted. You can even dictate the transcript by voice.
- Shows the transcript in the **spoken language** plus an **English translation**, with a
  toggle between them.
- Sample accounts are seeded in **Kannada, Malayalam, and Marathi** (reading the monsoon sky
  for ragi, the njattuvela planting calendar with rice-and-shrimp rotation, and spotting a
  sick cow days early).

### G. Local terms dictionary

A searchable glossary that connects the **village word** to the **standard name**. Someone
who only knows a pest by its local name will never find the right knowledge card otherwise.
Search works across the native script, the typed-out (transliterated) version, and the
standard name. Seeded with 19 real terms across six languages.

### H. Knowledge gaps board

Most sites only show what they *have*. This page is honest about what's **missing**:
unanswered questions (oldest first), topics people keep asking about with no card yet, cards
stuck "under review," and knowledge that exists in only one language. It turns gaps into a
to-do list the community can pick up.

### I. Translations

Knowledge cards can be translated by bilingual volunteers into seven languages. Crucially, a
translator **cannot approve their own translation** — a second speaker must review it. That's
the only safeguard that means anything when nobody on the core team reads the language.

### J. Open export

Any published knowledge card can be **downloaded as Markdown or JSON**, carrying its sources,
evidence label, and a ready-made citation. If the goal is to serve future generations, the
knowledge must be allowed to leave the platform — it's a commons, not a locked silo. (Draft
or unreviewed cards can't be exported, so caveats always travel with the content.)

### K. Organisations

Pages for FPOs, co-operatives, KVKs, universities, and NGOs. Their job here is to make
**verification social instead of bureaucratic**: rather than asking a farmer to upload land
records, an organisation that already knows them vouches for them publicly — and each page
states in plain words exactly what its badge does and doesn't cover.

### L. Notifications & following

Quiet on purpose — no engagement bait. You automatically follow a thread when you post or
reply to it, and you're told when someone answers (even a season later), when your post
becomes a knowledge card, when a card you wrote is published, or when a report you filed is
decided.

### M. Moderation (open to everyone)

The moderation queue is **public** — anyone can read it. Reports can be actioned or
dismissed, and **every decision is signed and time-stamped**. If misinformation, spam, or
scams ever take over, the whole project loses its point, so this is a core feature, not an
afterthought. It even tracks a "reports per 100 posts" health number.

### N. Photos, videos, and voice

- **Upload a photo or video** with a post. The feed shows it **large and uncropped** — a
  cropped photo of a diseased leaf might cut out the exact spot in question, so it's shown in
  full on a neutral backdrop.
- Uploads are **checked by their real file contents**, not just the filename.
- Images are **shrunk and re-compressed automatically** in the background (a 5.7 MB photo
  became 231 KB — 96% smaller), which also **strips hidden GPS location** from the photo for
  privacy. Videos are re-encoded; audio is compressed for low bandwidth.
- The heavy compression work runs **in the background**, so uploading never freezes the site
  for other people.
- **Voice input** is available when writing a post or a transcript, using the browser's own
  speech engine — nothing is sent away for transcription.

### O. Search

One search box covers **everything at once** — knowledge cards, discussions, and the local
terms dictionary — so a village word for a pest can lead you to the proper knowledge.

### P. Saved items

Your private shelf, with separate tabs for saved **knowledge cards** and saved
**discussions**. Saving is private and changes nothing for anyone else.

---

## 6. What the website looks like (the design)

The look was modelled on **Reddit**, adapted to this content:

- **Dark theme by default**, with a **one-click toggle to a light "paper" theme**. Your
  choice is remembered, and the page never flashes the wrong colour on load.
- A **permanent left sidebar** for navigation, a **centred search pill** at the top, and a
  **three-column layout** (nav · content · right-hand info rail).
- **Media-forward feed:** attribution first, then the title, a short teaser line, then the big
  image/video — click through for the full post and comments.
- **Two feed densities** you can switch between and which are remembered: **Card** (roomy,
  with image) and **Compact** (tight single lines for fast scanning).
- **Reddit-style vote pills** with instant feedback.

Two deliberate design rules, both requested:
- **No hover effects anywhere.** Things respond to clicks and keyboard focus instead, which is
  honest on touch screens where hovering doesn't exist.
- **No drop shadows.** Depth comes from thin lines and flat colour steps — a clean, flat look.

It's also an **installable app (PWA)**: you can add it to a phone's home screen from the
browser, and things you've already opened (plus anything saved) stay readable **offline** —
important where internet is patchy.

---

## 7. Some decisions worth understanding

- **Only an up-vote, no down-vote.** On a knowledge commons, a down-vote is a way to bury an
  inconvenient but honest field report. The up-arrow just means "this helped me." Quality is
  handled by evidence labels and moderation, not by a popularity war.
- **District-level location only.** The system has **no field for an exact farm location**
  anywhere. Phone numbers are used for login and are **never shown** on any profile or post.
  Photo GPS is stripped on upload. Privacy is built into the data, not bolted on.
- **Experience is clearly separated from proven science** everywhere, through the evidence
  labels — a farmer's real result is respected *and* honestly labelled.
- **It is community knowledge, not official advice.** For anything urgent — a pest outbreak, a
  sick animal, chemicals near harvest — the app consistently points people to their local KVK
  or agriculture officer.

---

## 8. What's under the hood (the technical bits, kept short)

- **Backend (the engine):** Java with **Spring Boot**. Organised cleanly into controllers →
  services → repositories. It serves a REST API.
- **Database:** **H2** in memory for the demo (refills on each start). The same code runs on
  **PostgreSQL** by switching one profile — nothing else changes.
- **Frontend (the website):** **React** with Vite, plain CSS driven by theme variables.
- **Media:** validated by file contents, compressed on a background worker, stored on disk via
  a storage layer that can swap to cloud storage (S3/MinIO) later with no code change.
- **Safety built in:** rate limiting (stops spam and abuse by slowing down anyone hammering the
  server), input validation, and authorisation checks in the service layer.
- **Sized for ≥100 people using it at once**, with a clear path to grow beyond that.

Designed to run **locally first**; a mobile app can come later on the exact same backend.

---

## 9. The design documents

The thinking behind all of this lives in the [`docs/`](docs/00-README.md) folder:
- Product requirements (the "why" and "what")
- Database schema (how the data is organised)
- MVP feature list (what shipped, and why some "later" features were pulled forward)
- A 12-week build plan
- The system architecture (how the pieces fit, sized for real use)

---

## 10. Honest status

This is a **working demonstration build**, not a live product. Before it could go public it
would need: real phone-OTP login, a move to PostgreSQL with proper migrations, media on cloud
storage behind a CDN, a named grievance officer and takedown process (Indian IT Rules),
data-rights endpoints (Indian DPDP law), and a review by an Indian technology/privacy lawyer.

Everything described above actually works today — the login is the only deliberately fake
part. Photographs are from Unsplash.
