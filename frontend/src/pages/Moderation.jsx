import { useState } from 'react'
import { Link } from 'react-router-dom'
import { api } from '../lib/api'
import { useAuth } from '../lib/auth'
import { useAsync, useDocumentTitle } from '../lib/hooks'
import { longDate, reportReason, timeAgo } from '../lib/labels'
import {
  Chip,
  Empty,
  ErrorState,
  Field,
  Icons,
  Loading,
  Modal,
  Notice,
  SectionHead,
  StatusBadge,
} from '../components/ui'

const FILTERS = [
  ['open', 'Open'],
  ['actioned', 'Actioned'],
  ['dismissed', 'Dismissed'],
  ['', 'Everything'],
]

const OUTCOMES = [
  ['actioned', 'Action it', 'Removes the content from public view and records why.'],
  ['dismissed', 'Dismiss', 'The report does not require action. The content stays.'],
  ['reviewing', 'Keep reviewing', 'Needs more input before a decision.'],
]

function ResolveModal({ report, onClose, onDone }) {
  const [status, setStatus] = useState('actioned')
  const [note, setNote] = useState('')
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState(null)

  async function submit(e) {
    e.preventDefault()
    setBusy(true)
    setError(null)
    try {
      const updated = await api.resolveReport(report.id, { status, note })
      onDone(updated)
    } catch (err) {
      setError(err.message)
      setBusy(false)
    }
  }

  return (
    <Modal
      title="Resolve this report"
      sub="Your handle and the reason are recorded on the decision. Moderation on a commons should be visible."
      onClose={onClose}
      footer={
        <>
          <button type="button" className="btn" onClick={onClose} disabled={busy}>
            Cancel
          </button>
          <button type="submit" form="resolve-form" className="btn btn-primary" disabled={busy}>
            {busy ? 'Recording…' : 'Record decision'}
          </button>
        </>
      }
    >
      <form id="resolve-form" className="stack" onSubmit={submit}>
        {error && <Notice kind="error">{error}</Notice>}

        <div className="inset">
          <p className="tiny dim" style={{ margin: 0 }}>
            {reportReason(report.reason)} · reported by {report.reporterHandle}
          </p>
          <p className="small strong" style={{ margin: '4px 0 0' }}>
            {report.targetLabel}
          </p>
          {report.details && (
            <p className="small muted" style={{ margin: '8px 0 0' }}>
              {report.details}
            </p>
          )}
        </div>

        <Field label="Outcome">
          <div className="stack-sm">
            {OUTCOMES.map(([key, label, desc]) => (
              <button
                type="button"
                key={key}
                className={`choice${status === key ? ' on' : ''}`}
                onClick={() => setStatus(key)}
              >
                <span className="choice-title">{label}</span>
                <span className="choice-desc">{desc}</span>
              </button>
            ))}
          </div>
        </Field>

        <Field
          label="Decision note"
          hint="Written for the person reported and for anyone reading this queue later."
          htmlFor="m-note"
        >
          <textarea
            id="m-note"
            className="textarea"
            style={{ minHeight: 100 }}
            value={note}
            onChange={(e) => setNote(e.target.value)}
            placeholder="What you checked, and what you decided."
          />
        </Field>
      </form>
    </Modal>
  )
}

export default function Moderation() {
  useDocumentTitle('Moderation')
  const { signedIn, canModerate } = useAuth()
  const [filter, setFilter] = useState('open')
  const [active, setActive] = useState(null)

  const { data, error, loading, reload, setData } = useAsync(
    () => Promise.all([api.reports(filter), api.stats()]).then(([reports, stats]) => ({ reports, stats })),
    [filter],
  )

  return (
    <div className="wrap">
      <SectionHead
        as="h1"
        title="Moderation"
        sub="Open by design. If misinformation, product promotion or scams take hold, a knowledge commons loses the only thing it has — so the queue and every decision on it are readable by anyone."
      />

      <div className="split">
        <div>
          <div className="row-wrap" style={{ marginBottom: 20 }}>
            {FILTERS.map(([key, label]) => (
              <Chip key={key || 'all'} as="button" active={filter === key} onClick={() => setFilter(key)}>
                {label}
              </Chip>
            ))}
          </div>

          {loading && <Loading />}
          {error && <ErrorState error={error} onRetry={reload} />}

          {data && data.reports.length === 0 && (
            <Empty title="Nothing in this queue">
              A quiet queue is the goal, not a sign the tooling is unused.
            </Empty>
          )}

          {data && data.reports.length > 0 && (
            <div className="card card-pad">
              {data.reports.map((report, index) => (
                <article
                  key={report.id}
                  className="comment rise"
                  style={{ animationDelay: `${Math.min(index, 8) * 45}ms` }}
                >
                  <div className="between" style={{ alignItems: 'flex-start' }}>
                    <div style={{ minWidth: 0 }}>
                      <div className="row-wrap" style={{ gap: 7 }}>
                        <StatusBadge status={report.status} />
                        <span className="badge">{reportReason(report.reason)}</span>
                        <span className="tiny dim">
                          {report.targetType} · reported by {report.reporterHandle} ·{' '}
                          {timeAgo(report.createdAt)}
                        </span>
                      </div>

                      {report.targetType === 'post' ? (
                        <Link
                          to={`/posts/${report.targetId}`}
                          className="small strong"
                          style={{ display: 'block', margin: '8px 0 0' }}
                        >
                          {report.targetLabel}
                        </Link>
                      ) : (
                        <p className="small strong" style={{ margin: '8px 0 0' }}>
                          {report.targetLabel}
                        </p>
                      )}

                      {report.details && (
                        <p className="small muted" style={{ margin: '6px 0 0' }}>
                          {report.details}
                        </p>
                      )}

                      {report.status !== 'open' && report.resolutionNote && (
                        <div className="inset" style={{ marginTop: 12 }}>
                          <p className="tiny dim" style={{ margin: 0 }}>
                            Resolved by {report.resolvedBy}
                            {report.resolvedAt ? ` · ${longDate(report.resolvedAt)}` : ''}
                          </p>
                          <p className="small" style={{ margin: '4px 0 0' }}>
                            {report.resolutionNote}
                          </p>
                        </div>
                      )}
                    </div>

                    {report.status === 'open' || report.status === 'reviewing' ? (
                      canModerate ? (
                        <button
                          type="button"
                          className="btn btn-sm"
                          onClick={() => setActive(report)}
                          style={{ flexShrink: 0 }}
                        >
                          Review
                        </button>
                      ) : signedIn ? (
                        <span className="small muted" style={{ flexShrink: 0 }}>
                          Awaiting a reviewer
                        </span>
                      ) : (
                        <Link to="/signin" className="btn btn-sm" style={{ flexShrink: 0 }}>
                          Sign in
                        </Link>
                      )
                    ) : null}
                  </div>
                </article>
              ))}
            </div>
          )}
        </div>

        <aside className="stack" style={{ gap: 22 }}>
          {data && (
            <div className="panel">
              <h4>Queue health</h4>
              <dl className="kv" style={{ marginTop: 10, gridTemplateColumns: '110px minmax(0,1fr)' }}>
                <dt>Open reports</dt>
                <dd>{data.stats.openReports}</dd>
                <dt>Published posts</dt>
                <dd>{data.stats.posts}</dd>
                <dt>Reports per 100</dt>
                <dd>
                  {data.stats.posts > 0
                    ? Math.round((data.stats.openReports / data.stats.posts) * 100)
                    : 0}
                </dd>
              </dl>
              <p className="tiny muted" style={{ margin: '12px 0 0' }}>
                Moderation load per 100 posts is a pilot metric in its own right: if it climbs,
                the community is not self-correcting and the rules need work.
              </p>
            </div>
          )}

          <div className="panel">
            <h4 className="row" style={{ gap: 7 }}>
              {Icons.shield(15)} What moderators do here
            </h4>
            <ul className="small muted" style={{ margin: '8px 0 0', paddingLeft: '1.1em' }}>
              <li>Remove spam, promotion, scams and abuse.</li>
              <li>Correct or relabel content that overstates its evidence.</li>
              <li>Distil strong threads into cited knowledge cards.</li>
              <li>Hold a card under review when a claim is not yet verified.</li>
            </ul>
          </div>

          <div className="panel">
            <h4>What moderators do not do</h4>
            <p className="small muted" style={{ margin: '6px 0 0' }}>
              They do not rank content by popularity, promote sponsors, or raise an evidence
              label because a post was well received. Evidence changes only with evidence.
            </p>
          </div>
        </aside>
      </div>

      {active && (
        <ResolveModal
          report={active}
          onClose={() => setActive(null)}
          onDone={(updated) => {
            setData((current) => ({
              ...current,
              reports: current.reports.map((r) => (r.id === updated.id ? updated : r)),
            }))
            setActive(null)
            reload()
          }}
        />
      )}
    </div>
  )
}
