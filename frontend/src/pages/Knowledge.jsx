import { useSearchParams } from 'react-router-dom'
import { api } from '../lib/api'
import { useAsync, useDocumentTitle } from '../lib/hooks'
import { CARD_STATUS, EVIDENCE } from '../lib/labels'
import KnowledgeTile from '../components/KnowledgeTile'
import { Chip, Empty, ErrorState, Loading, SectionHead } from '../components/ui'

export default function Knowledge() {
  useDocumentTitle('Knowledge base')
  const [params, setParams] = useSearchParams()

  // "all" is a URL-only sentinel; the API treats an empty status as "no filter".
  const statusParam = params.get('status') ?? 'published'
  const status = statusParam === 'all' ? '' : statusParam
  const evidence = params.get('evidence') || ''
  const tag = params.get('tag') || ''
  const q = params.get('q') || ''
  const page = Number(params.get('page') || 0)

  const update = (patch) => {
    const next = new URLSearchParams(params)
    Object.entries(patch).forEach(([key, value]) => {
      if (value === null || value === undefined || value === '') next.delete(key)
      else next.set(key, String(value))
    })
    if (!('page' in patch)) next.delete('page')
    setParams(next)
  }

  const { data, error, loading, reload } = useAsync(
    () => api.cards({ status, evidence, tag, q, page, size: 12 }),
    [status, evidence, tag, q, page],
  )

  return (
    <div className="wrap">
      <SectionHead
        as="h1"
        title="Knowledge base"
        sub="Cards distilled from real discussions. Each one states where and when it applies, what evidence stands behind it, and which discussions and sources it came from — and keeps every revision."
      />

      <div className="card card-pad" style={{ marginBottom: 24 }}>
        <div className="stack-sm">
          <div>
            <span className="label tiny" style={{ display: 'block', marginBottom: 6 }}>
              Status
            </span>
            <div className="row-wrap">
              <Chip
                as="button"
                active={statusParam === 'published'}
                onClick={() => update({ status: 'published' })}
              >
                Published
              </Chip>
              <Chip
                as="button"
                active={statusParam === 'under_review'}
                onClick={() => update({ status: 'under_review' })}
              >
                Under review
              </Chip>
              <Chip as="button" active={statusParam === 'all'} onClick={() => update({ status: 'all' })}>
                Everything
              </Chip>
            </div>
          </div>

          <div>
            <span className="label tiny" style={{ display: 'block', marginBottom: 6 }}>
              Evidence level
            </span>
            <div className="row-wrap">
              {Object.entries(EVIDENCE).map(([key, info]) => (
                <Chip
                  key={key}
                  as="button"
                  active={evidence === key}
                  onClick={() => update({ evidence: evidence === key ? '' : key })}
                >
                  {info.label}
                </Chip>
              ))}
            </div>
          </div>

          {(tag || q) && (
            <div className="row-wrap">
              {tag && (
                <Chip as="button" active onClick={() => update({ tag: '' })}>
                  Tag: {tag} ×
                </Chip>
              )}
              {q && (
                <Chip as="button" active onClick={() => update({ q: '' })}>
                  “{q}” ×
                </Chip>
              )}
            </div>
          )}
        </div>
      </div>

      {loading && <Loading />}
      {error && <ErrorState error={error} onRetry={reload} />}

      {data && data.items.length === 0 && (
        <Empty title="No cards match that yet">
          A gap in the knowledge base is worth knowing about. If you have documented experience
          on this topic, a field note is the first step towards a card.
        </Empty>
      )}

      {data && data.items.length > 0 && (
        <>
          <p className="small muted">
            {data.total} {data.total === 1 ? 'card' : 'cards'}
            {status ? ` · ${CARD_STATUS[status] || status}` : ''}
          </p>

          <div className="grid cols-3">
            {data.items.map((card, index) => (
              <KnowledgeTile key={card.id} card={card} index={index} />
            ))}
          </div>

          {data.totalPages > 1 && (
            <div className="between" style={{ marginTop: 24 }}>
              <button
                type="button"
                className="btn btn-sm"
                disabled={page <= 0}
                onClick={() => update({ page: page - 1 })}
              >
                Previous
              </button>
              <span className="small muted">
                Page {page + 1} of {data.totalPages}
              </span>
              <button
                type="button"
                className="btn btn-sm"
                disabled={!data.hasNext}
                onClick={() => update({ page: page + 1 })}
              >
                Next
              </button>
            </div>
          )}
        </>
      )}
    </div>
  )
}
