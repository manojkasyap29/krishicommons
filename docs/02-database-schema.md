# Database Schema — Krishi Commons

**Engine:** PostgreSQL (via Supabase). **Auth:** Supabase Auth (phone OTP) → `auth.users`.
**Conventions:** `snake_case`, UUID PKs (`gen_random_uuid()`), `timestamptz` timestamps, soft-delete via `status`/`deleted_at` where useful. Enforce **Row-Level Security (RLS)** on every table — never trust the frontend.

This schema supports **all** domains/roles from day one even though V1 seeds only a few communities. It is intentionally normalized so the knowledge layer, evidence labels, tagging, i18n, and moderation are first-class — not bolted on.

---

## 0. Enum types

```sql
create type user_role as enum (
  'farmer','farm_labourer','fisher','aquaculture_worker','nursery_grower',
  'home_grower','student','teacher','scientist','kvk_staff','fpo','cooperative',
  'ngo','startup','buyer','technician','machinery_owner','other'
);

create type verification_level as enum (
  'unverified','phone_verified','organisation_verified','document_verified'
);

create type community_type as enum ('domain','geography','crop','profession');
create type membership_role as enum ('member','moderator','admin');

create type post_type as enum (
  'question','field_note','how_to','experiment','local_practice',
  'opportunity','research_summary','alert'
);

create type content_status as enum ('published','under_review','removed','archived','draft');

create type evidence_level as enum (
  'field_experience','community_confirmed','expert_reviewed','research_backed'
);

create type tag_category as enum (
  'domain','crop','livestock','fishery','location','season','method','language','other'
);

create type vote_target as enum ('post','comment');
create type report_target as enum ('post','comment','profile','knowledge_card');
create type report_status as enum ('open','reviewing','actioned','dismissed');
create type card_status as enum ('draft','under_review','published','archived');
create type source_type as enum ('internal_post','internal_comment','external_url','document');
create type season_enum as enum ('kharif','rabi','zaid','perennial','year_round','other');
```

---

## 1. Identity & trust

### profiles
Mirrors `auth.users` (1:1). Pseudonyms allowed; reputation is persistent.

```sql
create table profiles (
  id                  uuid primary key references auth.users(id) on delete cascade,
  handle              text unique not null,             -- pseudonym allowed
  display_name        text,
  avatar_url          text,
  bio                 text,
  primary_role        user_role not null default 'other',
  state               text,                             -- public ok
  district            text,                             -- public ok (NO exact GPS)
  primary_language    text not null default 'en',       -- BCP-47 / ISO code
  interests           text[] default '{}',              -- free interest tags
  verification_level  verification_level not null default 'unverified',
  reputation_score    integer not null default 0,
  is_banned           boolean not null default false,
  created_at          timestamptz not null default now(),
  updated_at          timestamptz not null default now()
);
create index on profiles (district);
create index on profiles (primary_role);
```

### organisations  (FPO / co-op / NGO / KVK / company)
```sql
create table organisations (
  id           uuid primary key default gen_random_uuid(),
  name         text not null,
  slug         text unique not null,
  org_type     user_role not null default 'fpo',   -- fpo/cooperative/ngo/kvk_staff/startup...
  description  text,
  state        text,
  district     text,
  verified     boolean not null default false,
  created_by   uuid references profiles(id),
  created_at   timestamptz not null default now()
);

create table organisation_members (
  organisation_id uuid references organisations(id) on delete cascade,
  profile_id      uuid references profiles(id) on delete cascade,
  role            membership_role not null default 'member',
  primary key (organisation_id, profile_id)
);
```

---

## 2. Communities

```sql
create table communities (
  id                   uuid primary key default gen_random_uuid(),
  name                 text not null,
  slug                 text unique not null,
  description          text,
  type                 community_type not null,   -- domain | geography | crop | profession
  parent_community_id  uuid references communities(id),  -- layered hierarchy
  rules                text,
  icon_url             text,
  member_count         integer not null default 0,     -- denormalized counter
  created_by           uuid references profiles(id),
  created_at           timestamptz not null default now()
);
create index on communities (parent_community_id);
create index on communities (type);

create table community_members (
  community_id uuid references communities(id) on delete cascade,
  profile_id   uuid references profiles(id) on delete cascade,
  role         membership_role not null default 'member',
  joined_at    timestamptz not null default now(),
  primary key (community_id, profile_id)
);
create index on community_members (profile_id);
```

---

## 3. Posts, revisions, comments

```sql
create table posts (
  id              uuid primary key default gen_random_uuid(),
  author_id       uuid not null references profiles(id),
  community_id    uuid not null references communities(id),
  type            post_type not null,
  title           text not null,
  body            text,                              -- markdown
  language        text not null default 'en',
  evidence_level  evidence_level not null default 'field_experience',
  status          content_status not null default 'published',
  -- lightweight local context promoted to columns for fast filtering:
  season          season_enum,
  observed_on     date,                              -- when the field event happened
  upvote_count    integer not null default 0,
  comment_count   integer not null default 0,
  is_opportunity  boolean generated always as (type = 'opportunity') stored,
  created_at      timestamptz not null default now(),
  updated_at      timestamptz not null default now(),
  deleted_at      timestamptz
);
create index on posts (community_id, created_at desc);
create index on posts (type);
create index on posts (author_id);

-- Full-text search (MVP search; upgrade to Meilisearch later)
alter table posts add column search_tsv tsvector
  generated always as (to_tsvector('simple', coalesce(title,'') || ' ' || coalesce(body,''))) stored;
create index posts_search_idx on posts using gin (search_tsv);

-- Edit history for transparency
create table post_revisions (
  id          uuid primary key default gen_random_uuid(),
  post_id     uuid not null references posts(id) on delete cascade,
  editor_id   uuid references profiles(id),
  title       text,
  body        text,
  created_at  timestamptz not null default now()
);
create index on post_revisions (post_id, created_at desc);

create table comments (
  id                 uuid primary key default gen_random_uuid(),
  post_id            uuid not null references posts(id) on delete cascade,
  author_id          uuid not null references profiles(id),
  parent_comment_id  uuid references comments(id) on delete cascade,  -- nesting
  body               text not null,
  status             content_status not null default 'published',
  upvote_count       integer not null default 0,
  created_at         timestamptz not null default now(),
  updated_at         timestamptz not null default now(),
  deleted_at         timestamptz
);
create index on comments (post_id);
create index on comments (parent_comment_id);
```

---

## 4. Tags (the local-context spine)

```sql
create table tags (
  id          uuid primary key default gen_random_uuid(),
  name        text not null,
  slug        text not null,
  category    tag_category not null,       -- domain/crop/location/season/method/...
  parent_tag_id uuid references tags(id),  -- e.g. location: Karnataka -> Kolar
  unique (slug, category)
);
create index on tags (category);

create table post_tags (
  post_id uuid references posts(id) on delete cascade,
  tag_id  uuid references tags(id)  on delete cascade,
  primary key (post_id, tag_id)
);
create index on post_tags (tag_id);
```

---

## 5. Engagement: votes, saves, follows

```sql
-- "Useful" vote. One row per user per target. Reputation derives from these, not raw popularity ranking.
create table votes (
  profile_id  uuid references profiles(id) on delete cascade,
  target_type vote_target not null,
  target_id   uuid not null,
  value       smallint not null default 1 check (value in (-1, 1)),
  created_at  timestamptz not null default now(),
  primary key (profile_id, target_type, target_id)
);
create index on votes (target_type, target_id);

create table saved_items (
  profile_id  uuid references profiles(id) on delete cascade,
  target_type vote_target not null,          -- reuse post/comment; extend if needed
  target_id   uuid not null,
  created_at  timestamptz not null default now(),
  primary key (profile_id, target_type, target_id)
);

-- Follow a post (notify on new replies) or a community handled via community_members.
create table post_follows (
  profile_id uuid references profiles(id) on delete cascade,
  post_id    uuid references posts(id) on delete cascade,
  created_at timestamptz not null default now(),
  primary key (profile_id, post_id)
);
```

---

## 6. Media / attachments

```sql
create table media_assets (
  id           uuid primary key default gen_random_uuid(),
  owner_id     uuid references profiles(id),
  storage_path text not null,                 -- Supabase Storage key
  mime_type    text,
  width        integer,
  height       integer,
  duration_s   integer,                       -- for voice/video later
  created_at   timestamptz not null default now()
);

create table post_media (
  post_id   uuid references posts(id) on delete cascade,
  media_id  uuid references media_assets(id) on delete cascade,
  position  smallint not null default 0,
  primary key (post_id, media_id)
);
```

---

## 7. Knowledge layer (the differentiator)

```sql
create table knowledge_cards (
  id                 uuid primary key default gen_random_uuid(),
  title              text not null,
  summary            text not null,
  body               text,                          -- markdown, current version
  status             card_status not null default 'draft',
  evidence_level     evidence_level not null default 'community_confirmed',
  -- applicability / local context:
  applicable_states  text[] default '{}',
  applicable_districts text[] default '{}',
  climate_note       text,
  season             season_enum,
  language           text not null default 'en',
  origin_post_id     uuid references posts(id),      -- knowledge lineage root
  created_by         uuid references profiles(id),
  last_reviewed_by   uuid references profiles(id),
  last_reviewed_at   timestamptz,
  current_version    integer not null default 1,
  created_at         timestamptz not null default now(),
  updated_at         timestamptz not null default now()
);
create index on knowledge_cards (status);

alter table knowledge_cards add column search_tsv tsvector
  generated always as (to_tsvector('simple', coalesce(title,'') || ' ' || coalesce(summary,'') || ' ' || coalesce(body,''))) stored;
create index kc_search_idx on knowledge_cards using gin (search_tsv);

-- Full version history (editable, auditable "wiki" behaviour)
create table knowledge_card_revisions (
  id                 uuid primary key default gen_random_uuid(),
  knowledge_card_id  uuid not null references knowledge_cards(id) on delete cascade,
  version            integer not null,
  title              text,
  summary            text,
  body               text,
  editor_id          uuid references profiles(id),
  change_note        text,
  created_at         timestamptz not null default now(),
  unique (knowledge_card_id, version)
);

-- Sources & citations: internal threads AND external references
create table knowledge_card_sources (
  id                 uuid primary key default gen_random_uuid(),
  knowledge_card_id  uuid not null references knowledge_cards(id) on delete cascade,
  source_type        source_type not null,
  post_id            uuid references posts(id),
  comment_id         uuid references comments(id),
  external_url       text,
  citation           text,
  created_at         timestamptz not null default now()
);
create index on knowledge_card_sources (knowledge_card_id);

-- Cards reuse the same tag vocabulary as posts
create table knowledge_card_tags (
  knowledge_card_id uuid references knowledge_cards(id) on delete cascade,
  tag_id            uuid references tags(id) on delete cascade,
  primary key (knowledge_card_id, tag_id)
);
```

---

## 8. Internationalization (i18n)

UI strings are translation keys in the app; **content** translations are stored so a card/post can have language variants with lineage.

```sql
create table languages (
  code        text primary key,      -- 'en','hi','kn','ta','te','ml',...
  name        text not null,
  native_name text,
  is_active   boolean not null default true
);

-- Community-contributed translations of knowledge cards (translation lineage)
create table knowledge_card_translations (
  id                 uuid primary key default gen_random_uuid(),
  knowledge_card_id  uuid not null references knowledge_cards(id) on delete cascade,
  language           text not null references languages(code),
  title              text not null,
  summary            text,
  body               text,
  translator_id      uuid references profiles(id),
  reviewed_by        uuid references profiles(id),
  status             card_status not null default 'draft',
  created_at         timestamptz not null default now(),
  unique (knowledge_card_id, language)
);
```

---

## 9. Moderation & trust

```sql
create table reports (
  id           uuid primary key default gen_random_uuid(),
  reporter_id  uuid references profiles(id),
  target_type  report_target not null,
  target_id    uuid not null,
  reason       text not null,
  details      text,
  status       report_status not null default 'open',
  resolved_by  uuid references profiles(id),
  resolved_at  timestamptz,
  created_at   timestamptz not null default now()
);
create index on reports (status);
create index on reports (target_type, target_id);

create table moderation_actions (
  id           uuid primary key default gen_random_uuid(),
  moderator_id uuid references profiles(id),
  community_id uuid references communities(id),
  target_type  report_target not null,
  target_id    uuid not null,
  action       text not null,           -- 'remove','restore','archive','warn','ban','label_evidence'
  note         text,
  created_at   timestamptz not null default now()
);

create table blocks (
  blocker_id uuid references profiles(id) on delete cascade,
  blocked_id uuid references profiles(id) on delete cascade,
  created_at timestamptz not null default now(),
  primary key (blocker_id, blocked_id)
);

-- Endorsements / reputation events (auditable; feeds reputation_score)
create table reputation_events (
  id          uuid primary key default gen_random_uuid(),
  profile_id  uuid references profiles(id) on delete cascade,
  kind        text not null,           -- 'post_upvoted','answer_accepted','card_authored','card_reviewed'
  points      integer not null,
  source_id   uuid,
  created_at  timestamptz not null default now()
);
create index on reputation_events (profile_id);
```

---

## 10. Opportunities (jobs/buyer/internship/machinery/training)
Opportunities are a `post_type`, but need a little structured metadata.

```sql
create table opportunity_details (
  post_id     uuid primary key references posts(id) on delete cascade,
  kind        text not null,            -- 'farm_job','buyer_request','internship','machinery','training','collaboration'
  location    text,                     -- district-level
  starts_on   date,
  ends_on     date,
  pay_range   text,
  contact_via text not null default 'in_app',  -- keep phone private until both agree
  is_open     boolean not null default true
);
```

---

## 11. Notifications

```sql
create table notifications (
  id          uuid primary key default gen_random_uuid(),
  profile_id  uuid references profiles(id) on delete cascade,
  kind        text not null,       -- 'new_reply','mention','card_published','report_resolved',...
  payload     jsonb not null default '{}',
  is_read     boolean not null default false,
  created_at  timestamptz not null default now()
);
create index on notifications (profile_id, is_read);
```

---

## 12. RLS & integrity notes (must-do, not optional)

- **Enable RLS on every table.** Public-read tables (`profiles` public columns, `communities`, published `posts`/`comments`/`knowledge_cards`) get read policies; writes restricted to owner or moderator/admin role.
- **Never expose** phone, exact GPS, land docs, or financial fields via any view. Precise location (if ever collected) lives in a separate opt-in table with no public policy.
- **Counters** (`upvote_count`, `comment_count`, `member_count`) maintained by triggers or edge functions; don't compute on read at scale.
- **Reputation** derived only from `reputation_events`; never ranks content by raw vote totals for "truth".
- **Soft delete** (`status='removed'`, `deleted_at`) preserves lineage for knowledge-card sources; hard-delete only on user data-erasure (DPDP) requests.
- **Search:** Postgres `tsvector` for MVP; migrate to Meilisearch when profiles/content grow and typo-tolerant faceted search is needed.

## 13. Entity relationship (text overview)

```
auth.users 1─1 profiles
profiles 1─* posts 1─* comments (self-nesting via parent_comment_id)
profiles *─* communities           (community_members)
communities self-ref               (parent_community_id)   -- layered tree
posts *─* tags                      (post_tags)
knowledge_cards *─* tags            (knowledge_card_tags)
knowledge_cards 1─* revisions / sources / translations
knowledge_cards *─1 origin post     (lineage)
profiles *─* profiles               (blocks, endorsements)
organisations *─* profiles          (organisation_members)
posts 1─0..1 opportunity_details
reports / moderation_actions        -> polymorphic (target_type,target_id)
```
