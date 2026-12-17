import { Link } from 'react-router-dom'
import { api } from '../lib/api'
import { useAsync, useDocumentTitle } from '../lib/hooks'
import { compact, placeOf, role as roleLabel } from '../lib/labels'
import KnowledgeTile from '../components/KnowledgeTile'
import { PostRow } from '../components/PostList'
import {
  Avatar,
  ErrorState,
  Icons,
  Loading,
  SectionHead,
  SmartImage,
} from '../components/ui'

const HERO_IMAGE =
  'https://images.unsplash.com/photo-1520052203542-d3095f1b6cf0?auto=format&fit=crop&w=1200&q=80'

export default function Home() {
  useDocumentTitle('')

  const { data, error, loading, reload } = useAsync(
    () =>
      Promise.all([
        api.stats(),
        api.featuredCards(),
        api.posts({ sort: 'recent', size: 5 }),
        api.posts({ unanswered: true, size: 4 }),
        api.communities(),
        api.contributors(),
        api.conversionCandidates(),
      ]).then(([stats, cards, recent, unanswered, communities, contributors, candidates]) => ({
        stats,
        cards,
        recent: recent.items,
        unanswered: unanswered.items,
        communities,
        contributors,
        candidates,
      })),
    [],
  )

  return (
    <div className="wrap">
      <section className="hero">
        <div className="hero-inner">
            <div className="rise">
              <p className="eyebrow">India · agriculture and allied livelihoods</p>
              <h1>
                Practical agricultural knowledge, recorded where it happened — and kept.
              </h1>
              <p className="lead" style={{ marginTop: 14 }}>
                A community-built commons for everyone who works with land, water and food.
                Questions get answered by people in comparable conditions, and the discussions
                that prove useful become structured, cited knowledge instead of disappearing
                down a feed.
              </p>

              <div className="row-wrap" style={{ gap: 10, marginTop: 22 }}>
                <Link to="/knowledge" className="btn btn-primary">
                  {Icons.book(16)} Browse the knowledge base
                </Link>
                <Link to="/explore" className="btn">
                  Read the discussions
                </Link>
              </div>

              <p className="small muted" style={{ marginTop: 18, marginBottom: 0 }}>
                Every contribution carries its district, season and an evidence label — so
                nobody mistakes one grower&rsquo;s result for a universal recommendation.
              </p>
            </div>

          <div className="hero-img rise" style={{ animationDelay: '90ms' }}>
            <SmartImage
              src={HERO_IMAGE}
              alt="A farmer working in a rice field"
              ratio="ratio-tall"
            />
          </div>
        </div>
      </section>

      <div>
        {loading && <Loading />}
        {error && <ErrorState error={error} onRetry={reload} />}

        {data && (
          <>
            <div className="stat-strip rise" style={{ marginBottom: 40 }}>
              <div className="stat">
                <div className="stat-num">{compact(data.stats.knowledgeCards)}</div>
                <div className="stat-label">Published knowledge cards</div>
              </div>
              <div className="stat">
                <div className="stat-num">{compact(data.stats.posts)}</div>
                <div className="stat-label">Documented discussions</div>
              </div>
              <div className="stat">
                <div className="stat-num">{compact(data.stats.contributors)}</div>
                <div className="stat-label">Contributors</div>
              </div>
              <div className="stat">
                <div className="stat-num">{data.stats.answeredShare}%</div>
                <div className="stat-label">Discussions with a reply</div>
              </div>
            </div>

            <section style={{ marginBottom: 44 }}>
              <SectionHead
                title="From the knowledge base"
                sub="Each card was distilled from real discussions, states where it applies, and cites its sources."
                action={
                  <Link to="/knowledge" className="btn btn-sm">
                    All cards
                  </Link>
                }
              />
              <div className="grid cols-4">
                {data.cards.map((card, index) => (
                  <KnowledgeTile key={card.id} card={card} index={index} />
                ))}
              </div>
            </section>

            <div className="split">
              <div className="stack" style={{ gap: 44 }}>
                <section>
                  <SectionHead
                    title="Recent from the field"
                    sub="The newest questions, field notes and documented practice."
                    action={
                      <Link to="/explore" className="btn btn-sm">
                        Browse all
                      </Link>
                    }
                  />
                  <div className="feed">
                    {data.recent.map((post, index) => (
                      <PostRow key={post.id} post={post} index={index} view="card" />
                    ))}
                  </div>
                </section>

                {data.unanswered.length > 0 && (
                  <section>
                    <SectionHead
                      title="Nobody has answered these yet"
                      sub="Someone is waiting on a specific, local answer."
                      action={
                        <Link to="/explore?unanswered=true" className="btn btn-sm">
                          See all
                        </Link>
                      }
                    />
                    <div className="feed">
                      {data.unanswered.map((post, index) => (
                        <PostRow key={post.id} post={post} index={index} view="card" />
                      ))}
                    </div>
                  </section>
                )}
              </div>

              <aside className="stack" style={{ gap: 24 }}>
                <div className="panel">
                  <h4>How a discussion becomes knowledge</h4>
                  <div className="lineage" style={{ marginTop: 12 }}>
                    {[
                      ['Someone documents what happened', 'A question or a field note, with district, season and conditions.'],
                      ['The community responds', 'Others confirm, contradict or add from comparable conditions.'],
                      ['A moderator distils it', 'Into a card stating where it applies, with its sources cited.'],
                      ['It stays findable', 'Versioned, searchable, and still linked to the discussion it came from.'],
                    ].map(([title, desc], index, arr) => (
                      <div className="lineage-step" key={title}>
                        <div className="lineage-rail">
                          <span className={`lineage-dot${index === arr.length - 1 ? ' filled' : ''}`} />
                          {index < arr.length - 1 && <span className="lineage-line" />}
                        </div>
                        <div className="lineage-body">
                          <div className="small strong">{title}</div>
                          <div className="tiny muted">{desc}</div>
                        </div>
                      </div>
                    ))}
                  </div>
                </div>

                {data.candidates.length > 0 && (
                  <div>
                    <h4 style={{ marginBottom: 10 }}>Threads worth distilling</h4>
                    <p className="tiny muted" style={{ marginBottom: 12 }}>
                      Active discussions that do not yet have a knowledge card.
                    </p>
                    <div className="card card-pad stack-sm">
                      {data.candidates.slice(0, 4).map((post) => (
                        <Link key={post.id} to={`/posts/${post.id}`} className="small strong clamp-2">
                          {post.title}
                        </Link>
                      ))}
                    </div>
                  </div>
                )}

                <div>
                  <h4 style={{ marginBottom: 10 }}>Communities</h4>
                  <div className="card card-pad stack-sm">
                    {data.communities.slice(0, 8).map((c) => (
                      <div key={c.slug} className="between">
                        <Link to={`/c/${c.slug}`} className="small strong">
                          {c.name}
                        </Link>
                        <span className="tiny dim">{c.postCount}</span>
                      </div>
                    ))}
                    <Link to="/communities" className="small" style={{ paddingTop: 6 }}>
                      All communities →
                    </Link>
                  </div>
                </div>

                <div>
                  <h4 style={{ marginBottom: 10 }}>Contributors</h4>
                  <div className="card card-pad stack-sm">
                    {data.contributors.slice(0, 6).map((p) => (
                      <Link key={p.handle} to={`/people/${p.handle}`} className="row" style={{ gap: 10 }}>
                        <Avatar profile={p} size={32} />
                        <span style={{ minWidth: 0 }}>
                          <span className="small strong" style={{ display: 'block' }}>
                            {p.displayName}
                          </span>
                          <span className="tiny dim" style={{ display: 'block' }}>
                            {roleLabel(p.role)}
                            {placeOf(p) ? ` · ${placeOf(p)}` : ''}
                          </span>
                        </span>
                      </Link>
                    ))}
                  </div>
                </div>
              </aside>
            </div>
          </>
        )}
      </div>
    </div>
  )
}
