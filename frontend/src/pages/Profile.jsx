import { Link, useParams } from 'react-router-dom'
import { api } from '../lib/api'
import { useAuth } from '../lib/auth'
import { useAsync, useDocumentTitle } from '../lib/hooks'
import {
  compact,
  longDate,
  placeOf,
  orgType,
  role as roleLabel,
  verification as verificationLabel,
} from '../lib/labels'
import PostList from '../components/PostList'
import { Avatar, Empty, ErrorState, Icons, Loading, SectionHead } from '../components/ui'

export default function Profile() {
  const { handle } = useParams()
  const { profile: me } = useAuth()

  const { data, error, loading, reload } = useAsync(
    () =>
      Promise.all([
        api.profile(handle),
        api.profilePosts(handle),
        api.profileOrganisations(handle),
      ]).then(([profile, posts, organisations]) => ({ profile, posts, organisations })),
    [handle],
  )

  useDocumentTitle(data?.profile?.displayName || 'Contributor')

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

  const { profile, posts, organisations } = data
  const isMe = me?.handle === profile.handle

  return (
    <div className="wrap">
      <div className="card card-pad rise" style={{ marginBottom: 28 }}>
        <div className="between" style={{ alignItems: 'flex-start' }}>
          <div className="row" style={{ gap: 18, alignItems: 'flex-start' }}>
            <Avatar profile={profile} size={64} />
            <div style={{ maxWidth: 620 }}>
              <h1 style={{ fontSize: '1.7rem' }}>{profile.displayName}</h1>
              <div className="row-wrap" style={{ gap: 8, marginTop: 8 }}>
                <span className="badge">{roleLabel(profile.role)}</span>
                <span
                  className={`badge ${
                    profile.verificationLevel === 'document_verified'
                      ? 'ev-expert_reviewed'
                      : profile.verificationLevel === 'organisation_verified'
                        ? 'ev-community_confirmed'
                        : ''
                  }`}
                >
                  {Icons.shield(11)} {verificationLabel(profile.verificationLevel)}
                </span>
                {placeOf(profile) && (
                  <span className="badge">
                    {Icons.pin(11)} {placeOf(profile)}
                  </span>
                )}
              </div>
              {profile.bio && (
                <p className="lead" style={{ marginTop: 14, marginBottom: 0, fontSize: '1rem' }}>
                  {profile.bio}
                </p>
              )}
            </div>
          </div>

          {isMe && (
            <Link to="/saved" className="btn btn-sm">
              {Icons.bookmark(14)} Saved items
            </Link>
          )}
        </div>

        <div className="stat-strip" style={{ marginTop: 22, border: 0, borderTop: '1px solid var(--line)', borderRadius: 0 }}>
          <div className="stat">
            <div className="stat-num">{compact(profile.reputation)}</div>
            <div className="stat-label">Contribution score</div>
          </div>
          <div className="stat">
            <div className="stat-num">{posts.length}</div>
            <div className="stat-label">Posts</div>
          </div>
          <div className="stat">
            <div className="stat-num">
              {posts.filter((p) => p.knowledgeCardId).length}
            </div>
            <div className="stat-label">Became knowledge cards</div>
          </div>
          <div className="stat">
            <div className="stat-num" style={{ fontSize: '1.05rem', paddingTop: 6 }}>
              {longDate(profile.createdAt)}
            </div>
            <div className="stat-label">Contributing since</div>
          </div>
        </div>
      </div>

      <div className="split">
        <div>
          <SectionHead
            title="Contributions"
            sub="A persistent record is what makes a pseudonym trustworthy here."
          />
          {posts.length === 0 ? (
            <Empty title="No posts yet">
              Nothing published under this handle so far.
            </Empty>
          ) : (
            <PostList posts={posts} />
          )}
        </div>

        <aside className="stack" style={{ gap: 22 }}>
          {profile.expertise && (
            <div className="panel">
              <h4>Works on</h4>
              <p className="small" style={{ margin: '6px 0 0' }}>
                {profile.expertise}
              </p>
            </div>
          )}

          {organisations.length > 0 && (
            <div className="panel">
              <h4 className="row" style={{ gap: 7 }}>
                {Icons.building(15)} Organisations
              </h4>
              <p className="tiny muted" style={{ margin: "6px 0 10px" }}>
                Verification here is social, not bureaucratic: a body that already knows this
                person vouches for them, and says what that covers.
              </p>
              <div className="stack-sm">
                {organisations.map((org) => (
                  <Link key={org.slug} to={`/org/`} className="row" style={{ gap: 9, alignItems: "flex-start" }}>
                    <span style={{ marginTop: 2, color: org.verified ? "var(--forest)" : "var(--ink-4)", flexShrink: 0 }}>
                      {Icons.shield(14)}
                    </span>
                    <span style={{ minWidth: 0 }}>
                      <span className="small strong" style={{ display: "block" }}>
                        {org.name}
                      </span>
                      <span className="tiny dim" style={{ display: "block" }}>
                        {orgType(org.type)}
                        {org.verified ? " · verified" : " · self-declared"}
                      </span>
                    </span>
                  </Link>
                ))}
              </div>
            </div>
          )}

          {organisations.length === 0 && profile.organisation && (
            <div className="panel">
              <h4>Organisation</h4>
              <p className="small" style={{ margin: "6px 0 0" }}>
                {profile.organisation}
              </p>
              <p className="tiny dim" style={{ margin: "6px 0 0" }}>
                Stated by the contributor, not verified by that organisation.
              </p>
            </div>
          )}

          <div className="panel">
            <h4>How reputation works</h4>
            <p className="small muted" style={{ margin: '6px 0 0' }}>
              The score rises from useful posts and replies, and most of all from helping turn
              discussions into reviewed knowledge cards. It is not a follower count and cannot be
              bought.
            </p>
          </div>

          <div className="panel">
            <h4>What is not here</h4>
            <p className="small muted" style={{ margin: '6px 0 0' }}>
              No phone number, no exact location, no land records. Contact happens through the
              platform until both people agree otherwise.
            </p>
          </div>
        </aside>
      </div>
    </div>
  )
}
