import { useCallback, useMemo } from 'react'
import { useSearchParams } from 'react-router-dom'
import { api } from '../lib/api'
import {
  useAsync,
  useDocumentTitle,
  useInfiniteFeed,
  useScrollRestore,
} from '../lib/hooks'
import { EVIDENCE, POST_TYPES, TAG_CATEGORIES } from '../lib/labels'
import { InfiniteFeed, ViewToggle } from '../components/PostList'
import { Chip, Empty, ErrorState, Loading, SectionHead } from '../components/ui'

const SORTS = [
  ['recent', 'Most recent'],
  ['useful', 'Most useful'],
  ['discussed', 'Most discussed'],
]

export default function Explore() {
  useDocumentTitle('Discussions')
  const [params, setParams] = useSearchParams()

  const community = params.get('community') || ''
  const type = params.get('type') || ''
  const evidence = params.get('evidence') || ''
  const tag = params.get('tag') || ''
  const q = params.get('q') || ''
  const sort = params.get('sort') || 'recent'
  const unanswered = params.get('unanswered') === 'true'

  const update = (patch) => {
    const next = new URLSearchParams(params)
    Object.entries(patch).forEach(([key, value]) => {
      if (!value || value === 'false') next.delete(key)
      else next.set(key, String(value))
    })
    // The feed scrolls now, so there is no page to carry. Dropped rather than ignored,
    // so an old bookmarked ?page=3 does not sit in the URL meaning nothing.
    next.delete('page')
    setParams(next)
  }

  const { data: reference } = useAsync(
    () => Promise.all([api.communities(), api.tags()]).then(([c, t]) => ({ communities: c, tags: t })),
    [],
  )

  // One identity for "this particular feed". Changing a filter is a different feed and
  // starts over; scrolling is more of the same one.
  const feedKey = [community, type, evidence, tag, q, sort, unanswered].join('|')

  const loadPage = useCallback(
    (wanted) =>
      api.posts({ community, type, evidence, tag, q, sort, unanswered, page: wanted, size: 12 }),
    [community, type, evidence, tag, q, sort, unanswered],
  )

  const {
    items, loading, loadingMore, hasMore, error, total, loadMore,
  } = useInfiniteFeed(loadPage, feedKey)

  // Coming back from a post should not mean scrolling down from the top again.
  useScrollRestore(`explore:${feedKey}`, !loading && items.length > 0)

  const tagsByCategory = useMemo(() => {
    const grouped = {}
    ;(reference?.tags || []).forEach((t) => {
      grouped[t.category] = grouped[t.category] || []
      grouped[t.category].push(t)
    })
    return grouped
  }, [reference])

  const activeFilters = [community, type, evidence, tag, q].filter(Boolean).length + (unanswered ? 1 : 0)

  return (
    <div className="wrap">
      <SectionHead
        as="h1"
        title="Discussions"
        sub="Questions, field notes, documented practice and local alerts — filtered the way knowledge actually varies: by domain, crop, place, season and evidence."
        action={
          activeFilters > 0 ? (
            <button type="button" className="btn btn-sm" onClick={() => setParams(new URLSearchParams())}>
              Clear {activeFilters} filter{activeFilters === 1 ? '' : 's'}
            </button>
          ) : null
        }
      />

      <div className="split">
        <div>
          <div className="card card-pad" style={{ marginBottom: 20 }}>
            <div className="row-wrap" style={{ gap: 14 }}>
              <div className="field" style={{ minWidth: 190, flex: 1 }}>
                <label className="label tiny" htmlFor="f-community">
                  Community
                </label>
                <select
                  id="f-community"
                  className="select"
                  value={community}
                  onChange={(e) => update({ community: e.target.value })}
                >
                  <option value="">All communities</option>
                  {(reference?.communities || []).map((c) => (
                    <option key={c.slug} value={c.slug}>
                      {c.name}
                    </option>
                  ))}
                </select>
              </div>

              <div className="field" style={{ minWidth: 170, flex: 1 }}>
                <label className="label tiny" htmlFor="f-type">
                  Kind of post
                </label>
                <select
                  id="f-type"
                  className="select"
                  value={type}
                  onChange={(e) => update({ type: e.target.value })}
                >
                  <option value="">Every kind</option>
                  {Object.entries(POST_TYPES).map(([key, info]) => (
                    <option key={key} value={key}>
                      {info.label}
                    </option>
                  ))}
                </select>
              </div>

              <div className="field" style={{ minWidth: 180, flex: 1 }}>
                <label className="label tiny" htmlFor="f-evidence">
                  Evidence level
                </label>
                <select
                  id="f-evidence"
                  className="select"
                  value={evidence}
                  onChange={(e) => update({ evidence: e.target.value })}
                >
                  <option value="">Any evidence level</option>
                  {Object.entries(EVIDENCE).map(([key, info]) => (
                    <option key={key} value={key}>
                      {info.label}
                    </option>
                  ))}
                </select>
              </div>

              <div className="field" style={{ minWidth: 160, flex: 1 }}>
                <label className="label tiny" htmlFor="f-sort">
                  Order
                </label>
                <select
                  id="f-sort"
                  className="select"
                  value={sort}
                  onChange={(e) => update({ sort: e.target.value })}
                >
                  {SORTS.map(([key, label]) => (
                    <option key={key} value={key}>
                      {label}
                    </option>
                  ))}
                </select>
              </div>
            </div>

            <div className="row-wrap" style={{ marginTop: 14 }}>
              <Chip as="button" active={unanswered} onClick={() => update({ unanswered: !unanswered })}>
                Unanswered only
              </Chip>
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
          </div>

          {loading && <Loading />}
          {error && !loading && <ErrorState error={error} onRetry={loadMore} />}

          {!loading && items.length === 0 && !error && (
            <Empty title="Nothing matches those filters yet">
              That is useful information in itself — an unanswered corner of the commons. Try
              widening the filters, or contribute the first post on this topic.
            </Empty>
          )}

          {items.length > 0 && (
            <>
              <div className="between" style={{ marginBottom: 12 }}>
                <p className="small muted" style={{ margin: 0 }}>
                  {total ?? items.length} {total === 1 ? 'discussion' : 'discussions'}
                  {activeFilters > 0 ? ' matching your filters' : ''}
                </p>
                <ViewToggle />
              </div>

              <InfiniteFeed
                posts={items}
                hasMore={hasMore}
                loadingMore={loadingMore}
                onLoadMore={loadMore}
                endNote={
                  activeFilters > 0
                    ? 'That is every discussion matching these filters.'
                    : 'That is every discussion so far.'
                }
              />
            </>
          )}
        </div>

        <aside className="stack" style={{ gap: 22 }}>
          <div className="panel">
            <h4>Why the filters look like this</h4>
            <p className="small muted" style={{ margin: '6px 0 0' }}>
              Agricultural knowledge is not universal. The same practice can succeed in one
              district and fail in the next, so every post is tagged by domain, crop or species,
              location, season and method — and carries an honest evidence label.
            </p>
          </div>

          {Object.entries(tagsByCategory).map(([category, list]) => (
            <div key={category}>
              <h4 style={{ marginBottom: 10 }}>{TAG_CATEGORIES[category] || category}</h4>
              <div className="row-wrap">
                {list.slice(0, 14).map((t) => (
                  <Chip
                    key={t.slug}
                    as="button"
                    active={tag === t.slug}
                    onClick={() => update({ tag: tag === t.slug ? '' : t.slug })}
                  >
                    {t.name}
                  </Chip>
                ))}
              </div>
            </div>
          ))}
        </aside>
      </div>
    </div>
  )
}
