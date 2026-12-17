import { useEffect, useState } from 'react'
import { useSearchParams } from 'react-router-dom'
import { api } from '../lib/api'
import { useAsync, useDebounced, useDocumentTitle } from '../lib/hooks'
import KnowledgeTile from '../components/KnowledgeTile'
import PostList from '../components/PostList'
import { Empty, ErrorState, Icons, Loading, SectionHead } from '../components/ui'

const SUGGESTIONS = [
  'marigold',
  'leaf curl',
  'drip irrigation',
  'pond oxygen',
  'terrace',
  'ragi',
  'azolla',
  'soil carbon',
]

export default function SearchPage() {
  const [params, setParams] = useSearchParams()
  const initial = params.get('q') || ''
  const [term, setTerm] = useState(initial)
  const debounced = useDebounced(term, 350)

  useDocumentTitle(initial ? `Search: ${initial}` : 'Search')

  useEffect(() => {
    const next = new URLSearchParams(params)
    if (debounced.trim()) next.set('q', debounced.trim())
    else next.delete('q')
    setParams(next, { replace: true })
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [debounced])

  const { data, error, loading, reload } = useAsync(
    () => (debounced.trim().length >= 2 ? api.search(debounced.trim()) : Promise.resolve(null)),
    [debounced],
  )

  return (
    <div className="wrap">
      <SectionHead
        as="h1"
        title="Search the commons"
        sub="One query runs across both layers: the knowledge base first, then the discussions behind it."
      />

      <div className="card card-pad" style={{ marginBottom: 24 }}>
        <div className="topbar-search" style={{ maxWidth: 'none', marginLeft: 0 }}>
          <span className="search-icon">{Icons.search(16)}</span>
          <input
            className="search-input"
            style={{ fontSize: '1rem', padding: '12px 14px 12px 36px' }}
            value={term}
            onChange={(e) => setTerm(e.target.value)}
            placeholder="A crop, a symptom, a place, a method…"
            aria-label="Search"
            autoFocus
          />
        </div>

        <div className="row-wrap" style={{ marginTop: 14 }}>
          <span className="tiny dim">Try</span>
          {SUGGESTIONS.map((s) => (
            <button key={s} type="button" className="chip" onClick={() => setTerm(s)}>
              {s}
            </button>
          ))}
        </div>
      </div>

      {term.trim().length > 0 && term.trim().length < 2 && (
        <p className="small muted">Type at least two characters.</p>
      )}

      {loading && debounced.trim().length >= 2 && <Loading />}
      {error && <ErrorState error={error} onRetry={reload} />}

      {data && (
        <>
          <p className="small muted">
            {data.total} {data.total === 1 ? 'result' : 'results'} for “{debounced.trim()}”
          </p>

          {data.total === 0 && (
            <Empty title="Nothing found">
              This may be a genuine gap. If you have documented experience here, a field note is
              the first step towards filling it.
            </Empty>
          )}

          {data.cards.length > 0 && (
            <section style={{ marginBottom: 40 }}>
              <SectionHead
                title="Knowledge cards"
                sub="Distilled, cited and reviewed — start here."
              />
              <div className="grid cols-3">
                {data.cards.map((card, index) => (
                  <KnowledgeTile key={card.id} card={card} index={index} />
                ))}
              </div>
            </section>
          )}

          {data.posts.length > 0 && (
            <section>
              <SectionHead
                title="Discussions"
                sub="The raw material — individual experience, with its conditions attached."
              />
              <PostList posts={data.posts} />
            </section>
          )}
        </>
      )}

      {!data && debounced.trim().length < 2 && (
        <Empty title="What are you trying to find out?">
          Search works best with the thing you actually observed — a symptom, a crop and a place,
          or a method you are considering.
        </Empty>
      )}
    </div>
  )
}
