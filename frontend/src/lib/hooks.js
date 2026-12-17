import { useCallback, useEffect, useRef, useState } from 'react'

/**
 * Small data-fetching hook: runs the loader when its dependencies change,
 * ignores results from a superseded run, and exposes a manual reload.
 */
export function useAsync(loader, deps = []) {
  const [data, setData] = useState(null)
  const [error, setError] = useState(null)
  const [loading, setLoading] = useState(true)
  const [nonce, setNonce] = useState(0)
  const runRef = useRef(0)

  useEffect(() => {
    const run = ++runRef.current
    setLoading(true)
    setError(null)

    Promise.resolve()
      .then(loader)
      .then((result) => {
        if (run === runRef.current) {
          setData(result)
          setLoading(false)
        }
      })
      .catch((err) => {
        if (run === runRef.current) {
          setError(err)
          setLoading(false)
        }
      })
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [...deps, nonce])

  const reload = useCallback(() => setNonce((n) => n + 1), [])
  return { data, error, loading, reload, setData }
}

/** Debounced value, used for the search boxes so we are not firing per keystroke. */
export function useDebounced(value, delay = 320) {
  const [debounced, setDebounced] = useState(value)
  useEffect(() => {
    const timer = setTimeout(() => setDebounced(value), delay)
    return () => clearTimeout(timer)
  }, [value, delay])
  return debounced
}

export function useDocumentTitle(title) {
  useEffect(() => {
    document.title = title ? `${title} — Krishi Commons` : 'Krishi Commons'
  }, [title])
}

/**
 * A feed that grows as you scroll, instead of paging.
 *
 * `loadPage(page)` returns the API's PageView. Batches are appended rather than
 * replacing the list, and the next one is requested while you are still a screen away
 * from the end, so by the time you arrive the posts are already there.
 *
 * Two details worth knowing:
 *
 * - **Items are de-duplicated by id.** The API pages by offset, so a post arriving
 *   while you are halfway down would otherwise shift everything by one and show you
 *   the same row twice. A cursor would prevent that at the source; de-duplicating
 *   costs nothing and covers it for a feed of this size.
 * - **Filters reset the list.** Changing community, type or sort is a different feed,
 *   not more of this one, so `resetKey` starts over from the top.
 */
/**
 * Feeds already loaded in this session, kept so returning to one does not start over.
 *
 * Opening a post and pressing back should put the reader back where they were — and
 * that is impossible if the feed refetches from the first batch, because the page is
 * no longer tall enough to hold the position they left from. Keeping the rows means
 * the scroll position still refers to something.
 *
 * In memory only, and only a handful of feeds: this is for moving around the app, not
 * a cache. A reload starts fresh, which is the right behaviour — a reload is a request
 * for current data.
 */
const FEED_CACHE = new Map()
const FEED_CACHE_LIMIT = 4

function rememberFeed(key, state) {
  FEED_CACHE.delete(key)
  FEED_CACHE.set(key, state)
  while (FEED_CACHE.size > FEED_CACHE_LIMIT) {
    FEED_CACHE.delete(FEED_CACHE.keys().next().value)
  }
}

export function useInfiniteFeed(loadPage, resetKey) {
  const cached = FEED_CACHE.get(resetKey)

  const [items, setItems] = useState(cached?.items || [])
  const [page, setPage] = useState(cached?.page ?? 0)
  const [hasMore, setHasMore] = useState(cached ? cached.hasMore : true)
  const [loading, setLoading] = useState(!cached)
  const [loadingMore, setLoadingMore] = useState(false)
  const [error, setError] = useState(null)
  const [total, setTotal] = useState(cached?.total ?? null)

  const runRef = useRef(0)
  const seenRef = useRef(new Set(cached?.items?.map((i) => i.id) || []))
  const loadPageRef = useRef(loadPage)
  loadPageRef.current = loadPage
  const resetKeyRef = useRef(resetKey)
  resetKeyRef.current = resetKey

  // Start over whenever the feed itself changes — unless we have been here already.
  useEffect(() => {
    runRef.current += 1
    const remembered = FEED_CACHE.get(resetKey)

    if (remembered) {
      seenRef.current = new Set(remembered.items.map((i) => i.id))
      setItems(remembered.items)
      setPage(remembered.page)
      setHasMore(remembered.hasMore)
      setTotal(remembered.total)
      setLoading(false)
      setError(null)
      return
    }

    seenRef.current = new Set()
    setItems([])
    setPage(0)
    setHasMore(true)
    setError(null)
    setTotal(null)
    setLoading(true)
  }, [resetKey])

  const fetchPage = useCallback(async (wanted) => {
    const run = runRef.current
    try {
      const result = await loadPageRef.current(wanted)
      if (run !== runRef.current) return   // a newer feed superseded this request

      const fresh = (result.items || []).filter((item) => !seenRef.current.has(item.id))
      fresh.forEach((item) => seenRef.current.add(item.id))

      setItems((current) => {
        const next = wanted === 0 ? fresh : [...current, ...fresh]
        rememberFeed(resetKeyRef.current, {
          items: next,
          page: wanted,
          hasMore: Boolean(result.hasNext),
          total: result.total ?? null,
        })
        return next
      })
      setHasMore(Boolean(result.hasNext))
      setTotal(result.total ?? null)
      setPage(wanted)
    } catch (err) {
      if (run === runRef.current) setError(err)
    } finally {
      if (run === runRef.current) {
        setLoading(false)
        setLoadingMore(false)
      }
    }
  }, [])

  // First batch of a feed we have not seen before.
  useEffect(() => {
    if (loading && page === 0 && items.length === 0) fetchPage(0)
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [loading, resetKey])

  const loadMore = useCallback(() => {
    if (loading || loadingMore || !hasMore) return
    setLoadingMore(true)
    fetchPage(page + 1)
  }, [loading, loadingMore, hasMore, page, fetchPage])

  return { items, loading, loadingMore, hasMore, error, total, loadMore }
}

/**
 * Calls `onVisible` when the returned ref enters view.
 *
 * `rootMargin` is generous on purpose: the next batch should be requested while the
 * sentinel is still well below the fold, so loading finishes before the reader gets
 * there and the feed never visibly stalls.
 */
export function useOnVisible(onVisible, { rootMargin = '600px 0px', enabled = true } = {}) {
  const ref = useRef(null)
  const callbackRef = useRef(onVisible)
  callbackRef.current = onVisible

  useEffect(() => {
    const node = ref.current
    if (!node || !enabled) return undefined

    const observer = new IntersectionObserver(
      ([entry]) => {
        if (entry.isIntersecting) callbackRef.current()
      },
      { rootMargin },
    )
    observer.observe(node)
    return () => observer.disconnect()
  }, [rootMargin, enabled])

  return ref
}

/**
 * Puts the reader back where they were when they return to a feed.
 *
 * Opening a post and pressing back should not mean scrolling down again from the top.
 * The position is kept per key in sessionStorage — it belongs to this browsing session
 * and should not survive it — and restored once the feed has enough rows to scroll to
 * it, which is why `ready` matters.
 */
export function useScrollRestore(key, ready) {
  const restoredRef = useRef(false)

  useEffect(() => {
    if (!ready || restoredRef.current) return
    restoredRef.current = true

    const saved = Number(sessionStorage.getItem(`scroll:${key}`) || 0)
    if (saved <= 0) return undefined

    /*
     * Wait for the page to be tall enough to hold the position before jumping to it.
     *
     * Scrolling to 6000px on a document that is currently 2000px tall silently lands
     * at the bottom and looks like the restore simply did not happen. The rows come
     * back from the feed cache and then claim their reserved height over the next
     * frame or two, so this checks rather than guesses — and gives up after a second,
     * because a feed that never gets tall enough is one the reader has to scroll
     * themselves.
     */
    let frame = 0
    const deadline = performance.now() + 1000

    const tryRestore = () => {
      const enough = document.documentElement.scrollHeight >= saved + window.innerHeight * 0.5
      if (enough || performance.now() > deadline) {
        window.scrollTo(0, saved)
        return
      }
      frame = requestAnimationFrame(tryRestore)
    }
    frame = requestAnimationFrame(tryRestore)

    return () => cancelAnimationFrame(frame)
  }, [key, ready])

  useEffect(() => {
    function remember() {
      sessionStorage.setItem(`scroll:${key}`, String(window.scrollY))
    }
    window.addEventListener('scroll', remember, { passive: true })
    return () => {
      remember()
      window.removeEventListener('scroll', remember)
    }
  }, [key])
}
