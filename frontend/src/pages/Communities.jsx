import { useState } from 'react'
import { Link } from 'react-router-dom'
import { api } from '../lib/api'
import { useAuth } from '../lib/auth'
import { useAsync, useDocumentTitle } from '../lib/hooks'
import { ErrorState, Icons, Loading, SectionHead, SmartImage } from '../components/ui'

const GROUPS = [
  {
    type: 'domain',
    title: 'By domain',
    sub: 'Every agricultural and allied domain, not only field crops.',
  },
  {
    type: 'geography',
    title: 'By place',
    sub: 'State and district communities, because advice travels badly across agro-climatic zones.',
  },
  {
    type: 'profession',
    title: 'By occupation',
    sub: 'Work, equipment, training and research — the people around the growing.',
  },
]

function CommunityCard({ community, index, onToggle, busy, signedIn }) {
  return (
    <article className="card rise" style={{ animationDelay: `${Math.min(index, 8) * 45}ms` }}>
      <Link to={`/c/${community.slug}`} aria-hidden="true" tabIndex={-1}>
        <SmartImage src={community.imageUrl} alt="" ratio="ratio-wide" />
      </Link>
      <div className="card-pad stack-sm">
        <h3 style={{ fontSize: '1.08rem' }}>
          <Link to={`/c/${community.slug}`}>{community.name}</Link>
        </h3>
        <p className="small muted clamp-3" style={{ margin: 0 }}>
          {community.description}
        </p>
        <div className="between" style={{ marginTop: 6 }}>
          <span className="tiny dim row" style={{ gap: 12 }}>
            <span className="row" style={{ gap: 5 }}>
              {Icons.users(13)} {community.memberCount}
            </span>
            <span className="row" style={{ gap: 5 }}>
              {Icons.comment(13)} {community.postCount}
            </span>
          </span>
          {signedIn && (
            <button
              type="button"
              className={`btn btn-sm${community.joined ? ' on' : ''}`}
              onClick={() => onToggle(community.slug)}
              disabled={busy}
            >
              {community.joined ? 'Joined' : 'Join'}
            </button>
          )}
        </div>
      </div>
    </article>
  )
}

export default function Communities() {
  useDocumentTitle('Communities')
  const { signedIn } = useAuth()
  const { data, error, loading, reload, setData } = useAsync(() => api.communities(), [])
  const [busy, setBusy] = useState(null)

  async function toggle(slug) {
    setBusy(slug)
    try {
      const updated = await api.toggleMembership(slug)
      setData((current) => current.map((c) => (c.slug === slug ? { ...c, ...updated } : c)))
    } catch (err) {
      window.alert(err.message)
    } finally {
      setBusy(null)
    }
  }

  return (
    <div className="wrap">
      <SectionHead
        as="h1"
        title="Communities"
        sub="Layered on purpose: a post lives in one community but carries tags across crop, place, season and method. One structure cannot hold agriculture; overlapping ones can."
      />

      {loading && <Loading />}
      {error && <ErrorState error={error} onRetry={reload} />}

      {data && (
        <div className="stack" style={{ gap: 48 }}>
          {GROUPS.map((group) => {
            const list = data.filter((c) => c.type === group.type)
            if (list.length === 0) return null
            return (
              <section key={group.type}>
                <SectionHead title={group.title} sub={group.sub} as="h2" />
                <div className="grid cols-3">
                  {list.map((community, index) => (
                    <CommunityCard
                      key={community.slug}
                      community={community}
                      index={index}
                      onToggle={toggle}
                      busy={busy === community.slug}
                      signedIn={signedIn}
                    />
                  ))}
                </div>
              </section>
            )
          })}
        </div>
      )}
    </div>
  )
}
