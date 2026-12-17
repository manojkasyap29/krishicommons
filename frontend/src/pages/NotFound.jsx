import { Link } from 'react-router-dom'
import { useDocumentTitle } from '../lib/hooks'

export default function NotFound() {
  useDocumentTitle('Not found')

  return (
    <div className="wrap">
      <div className="read rise" style={{ padding: '40px 0' }}>
        <p className="eyebrow">404</p>
        <h1>That page is not here</h1>
        <p className="lead" style={{ marginTop: 12 }}>
          The link may be old, or the content may have been removed by a moderator. Decisions of
          that kind are recorded on the open moderation queue.
        </p>
        <div className="row-wrap" style={{ gap: 10, marginTop: 20 }}>
          <Link to="/" className="btn btn-primary">
            Back to the home page
          </Link>
          <Link to="/knowledge" className="btn">
            Knowledge base
          </Link>
          <Link to="/moderation" className="btn">
            Moderation queue
          </Link>
        </div>
      </div>
    </div>
  )
}
