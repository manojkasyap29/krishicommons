import { Link } from 'react-router-dom'
import { api } from '../lib/api'
import { useAsync, useDocumentTitle } from '../lib/hooks'
import { orgType } from '../lib/labels'
import { ErrorState, Icons, Loading, SectionHead, SmartImage } from '../components/ui'

export default function Organisations() {
  useDocumentTitle('Organisations')
  const { data, error, loading, reload } = useAsync(() => api.organisations(), [])

  return (
    <div className="wrap">
      <SectionHead
        as="h1"
        title="Organisations"
        sub="FPOs, co-operatives, KVKs, universities and NGOs. They exist here to make verification social rather than bureaucratic — instead of asking a farmer to upload land records, an organisation that already knows them says so publicly, and states exactly what it is willing to vouch for."
      />

      {loading && <Loading />}
      {error && <ErrorState error={error} onRetry={reload} />}

      {data && (
        <div className="grid cols-2">
          {data.map((org, index) => (
            <article
              key={org.slug}
              className="card rise"
              style={{ animationDelay: `${index * 50}ms` }}
            >
              <Link to={`/org/${org.slug}`} aria-hidden="true" tabIndex={-1}>
                <SmartImage src={org.imageUrl} alt="" ratio="ratio-wide" />
              </Link>
              <div className="card-pad stack-sm">
                <div className="row-wrap">
                  <span className="badge">{orgType(org.type)}</span>
                  {org.verified ? (
                    <span className="badge ev-expert_reviewed">
                      {Icons.shield(11)} Verified organisation
                    </span>
                  ) : (
                    <span className="badge status-under_review">Self-declared</span>
                  )}
                </div>

                <h3 style={{ fontSize: '1.1rem' }}>
                  <Link to={`/org/${org.slug}`}>{org.name}</Link>
                </h3>

                <p className="small muted clamp-3" style={{ margin: 0 }}>
                  {org.description}
                </p>

                <div className="row tiny dim" style={{ gap: 14, marginTop: 4 }}>
                  <span className="row" style={{ gap: 5 }}>
                    {Icons.pin(12)} {[org.district, org.state].filter(Boolean).join(', ')}
                  </span>
                  <span className="row" style={{ gap: 5 }}>
                    {Icons.users(12)} {org.memberCount} on the platform
                  </span>
                </div>
              </div>
            </article>
          ))}
        </div>
      )}
    </div>
  )
}
