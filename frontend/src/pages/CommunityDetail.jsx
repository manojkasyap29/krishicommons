import { useState } from 'react'
import { Link, useParams } from 'react-router-dom'
import { api } from '../lib/api'
import { useAuth } from '../lib/auth'
import { useAsync, useDocumentTitle } from '../lib/hooks'
import PostList, { ViewToggle } from '../components/PostList'
import { Empty, ErrorState, Icons, Loading, SmartImage } from '../components/ui'

export default function CommunityDetail() {
  const { slug } = useParams()
  const { signedIn } = useAuth()
  const [busy, setBusy] = useState(false)

  const { data, error, loading, reload, setData } = useAsync(
    () =>
      Promise.all([api.community(slug), api.posts({ community: slug, sort: 'recent', size: 20 })])
        .then(([community, posts]) => ({ community, posts: posts.items, total: posts.total })),
    [slug],
  )

  useDocumentTitle(data?.community?.name || 'Community')

  async function toggle() {
    setBusy(true)
    try {
      const updated = await api.toggleMembership(slug)
      setData((current) => ({ ...current, community: { ...current.community, ...updated } }))
    } catch (err) {
      window.alert(err.message)
    } finally {
      setBusy(false)
    }
  }

  if (loading) {
    return (
      <div className="wrap">
        <Loading />
      </div>
    )
  }
  if (error) {
    return (
      <div className="wrap">
        <ErrorState error={error} onRetry={reload} />
      </div>
    )
  }

  const { community, posts, total } = data

  return (
    <div className="wrap">
      <div className="card rise" style={{ marginBottom: 28 }}>
        <SmartImage
          src={community.imageUrl}
          alt=""
          ratio="ratio-wide"
          className="ratio-wide"
        />
        <div className="card-pad">
          <div className="between" style={{ alignItems: 'flex-start' }}>
            <div style={{ maxWidth: 680 }}>
              <p className="eyebrow" style={{ marginBottom: 6 }}>
                {community.type === 'geography'
                  ? 'Place community'
                  : community.type === 'profession'
                    ? 'Occupation community'
                    : 'Domain community'}
                {community.parentSlug && (
                  <>
                    {' · '}
                    <Link to={`/c/${community.parentSlug}`}>within {community.parentSlug}</Link>
                  </>
                )}
              </p>
              <h1 style={{ fontSize: '1.9rem' }}>{community.name}</h1>
              <p className="lead" style={{ marginTop: 10, marginBottom: 0 }}>
                {community.description}
              </p>
            </div>

            <div className="stack-sm" style={{ alignItems: 'flex-end', flexShrink: 0 }}>
              {signedIn ? (
                <button
                  type="button"
                  className={`btn${community.joined ? ' on' : ' btn-primary'}`}
                  onClick={toggle}
                  disabled={busy}
                >
                  {community.joined ? 'Joined' : 'Join community'}
                </button>
              ) : (
                <Link to="/signin" className="btn btn-primary">
                  Sign in to join
                </Link>
              )}
              <span className="tiny dim row" style={{ gap: 12 }}>
                <span className="row" style={{ gap: 5 }}>
                  {Icons.users(13)} {community.memberCount} members
                </span>
                <span className="row" style={{ gap: 5 }}>
                  {Icons.comment(13)} {total} posts
                </span>
              </span>
            </div>
          </div>
        </div>
      </div>

      <div className="split">
        <div>
          {posts.length === 0 ? (
            <Empty
              title="No posts here yet"
              action={
                signedIn ? (
                  <Link to={`/new?community=${community.slug}`} className="btn btn-primary btn-sm">
                    Write the first one
                  </Link>
                ) : (
                  <Link to="/signin" className="btn btn-primary btn-sm">
                    Sign in to contribute
                  </Link>
                )
              }
            >
              A new community is an honest empty shelf. The first few documented posts are what
              make it worth returning to.
            </Empty>
          ) : (
            <>
              <div className="between" style={{ marginBottom: 12 }}>
                <p className="small muted" style={{ margin: 0 }}>
                  {total} {total === 1 ? 'post' : 'posts'}
                </p>
                <ViewToggle />
              </div>
              <PostList posts={posts} />
            </>
          )}
        </div>

        <aside className="stack" style={{ gap: 22 }}>
          {community.rules && (
            <div className="panel">
              <h4 className="row" style={{ gap: 7 }}>
                {Icons.shield(15)} Community rule
              </h4>
              <p className="small" style={{ margin: '8px 0 0' }}>
                {community.rules}
              </p>
            </div>
          )}

          <div className="panel">
            <h4>Posting here</h4>
            <p className="small muted" style={{ margin: '6px 0 10px' }}>
              Choose the kind of post that matches what you actually have — a question, a field
              note, a documented how-to, an experiment, a local practice, an opportunity, a
              research summary or an alert.
            </p>
            {signedIn && (
              <Link to={`/new?community=${community.slug}`} className="btn btn-sm btn-block">
                Contribute to {community.name}
              </Link>
            )}
          </div>
        </aside>
      </div>
    </div>
  )
}
