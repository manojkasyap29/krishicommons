import { Link, useParams } from 'react-router-dom'
import { api } from '../lib/api'
import { useAsync, useDocumentTitle } from '../lib/hooks'
import {
  orgType,
  placeOf,
  role as roleLabel,
  verification as verificationLabel,
} from '../lib/labels'
import PostList from '../components/PostList'
import { Avatar, Empty, ErrorState, Icons, Loading, SectionHead, SmartImage } from '../components/ui'

export default function OrganisationDetail() {
  const { slug } = useParams()
  const { data, error, loading, reload } = useAsync(() => api.organisation(slug), [slug])
  useDocumentTitle(data?.organisation?.name || 'Organisation')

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

  const { organisation: org, members, posts } = data

  return (
    <div className="wrap">
      <p className="small muted" style={{ marginBottom: 16 }}>
        <Link to="/organisations">Organisations</Link> <span className="meta-sep">/</span>{' '}
        <span className="dim">{org.name}</span>
      </p>

      <div className="card rise" style={{ marginBottom: 28 }}>
        <SmartImage src={org.imageUrl} alt="" ratio="ratio-wide" />
        <div className="card-pad">
          <div className="row-wrap" style={{ marginBottom: 10 }}>
            <span className="badge">{orgType(org.type)}</span>
            {org.verified ? (
              <span className="badge ev-expert_reviewed">
                {Icons.shield(11)} Verified organisation
              </span>
            ) : (
              <span className="badge status-under_review">Self-declared</span>
            )}
            <span className="badge">
              {Icons.pin(11)} {[org.district, org.state].filter(Boolean).join(', ')}
            </span>
          </div>

          <h1 style={{ fontSize: '1.8rem' }}>{org.name}</h1>
          <p className="lead" style={{ marginTop: 10, marginBottom: 0, maxWidth: 740 }}>
            {org.description}
          </p>
        </div>
      </div>

      <div className="split">
        <div>
          <SectionHead
            title="What its members have contributed"
            sub="An organisation's standing here is simply the documented work of the people in it."
          />
          {posts.length === 0 ? (
            <Empty title="No posts from members yet">
              Nobody attached to this organisation has published to the commons so far.
            </Empty>
          ) : (
            <PostList posts={posts} />
          )}
        </div>

        <aside className="stack" style={{ gap: 22 }}>
          <div className="panel">
            <h4 className="row" style={{ gap: 7 }}>
              {Icons.shield(15)} What this badge means
            </h4>
            <p className="small" style={{ margin: '8px 0 0' }}>
              {org.verificationNote}
            </p>
            <p className="tiny muted" style={{ margin: '10px 0 0' }}>
              Badges say exactly what was checked and nothing more. Nothing here implies
              government approval.
            </p>
          </div>

          <div>
            <h4 style={{ marginBottom: 10 }}>
              People ({members.length})
            </h4>
            <div className="card card-pad stack-sm">
              {members.map((m) => (
                <Link
                  key={m.profile.handle}
                  to={`/people/${m.profile.handle}`}
                  className="row"
                  style={{ gap: 10, alignItems: 'flex-start' }}
                >
                  <Avatar profile={m.profile} size={34} />
                  <span style={{ minWidth: 0 }}>
                    <span className="small strong" style={{ display: 'block' }}>
                      {m.profile.displayName}
                      {m.role === 'admin' && (
                        <span className="badge" style={{ marginLeft: 6 }}>
                          admin
                        </span>
                      )}
                    </span>
                    <span className="tiny dim" style={{ display: 'block' }}>
                      {m.title || roleLabel(m.profile.role)}
                    </span>
                    <span className="tiny dim" style={{ display: 'block' }}>
                      {placeOf(m.profile)}
                      {placeOf(m.profile) ? ' · ' : ''}
                      {verificationLabel(m.profile.verificationLevel)}
                    </span>
                  </span>
                </Link>
              ))}
            </div>
          </div>

          <div className="panel">
            <h4>Why organisations are here</h4>
            <p className="small muted" style={{ margin: '6px 0 0' }}>
              Trust in a commons has to come from somewhere. Asking individuals for documents is
              slow, exclusionary and a privacy risk. Letting a body that already knows someone
              vouch for them — and saying publicly what that vouching covers — gets most of the
              benefit with none of those costs.
            </p>
          </div>
        </aside>
      </div>
    </div>
  )
}
