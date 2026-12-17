import { useCallback, useEffect, useState } from 'react'

const KEY = 'krishi.feedview'
const EVENT = 'krishi:viewmode-changed'

export function readViewMode() {
  try {
    const stored = localStorage.getItem(KEY)
    if (stored === 'card' || stored === 'compact') return stored
  } catch {
    /* private browsing — fall through to the default */
  }
  return 'card'
}

/**
 * Feed density, shared across every feed and remembered between visits. Kept in a module
 * event rather than context so a toggle on one page updates lists already mounted
 * elsewhere without threading props through pages that do not care.
 */
export function useViewMode() {
  const [mode, setMode] = useState(readViewMode)

  useEffect(() => {
    const handler = (e) => setMode(e.detail)
    window.addEventListener(EVENT, handler)
    return () => window.removeEventListener(EVENT, handler)
  }, [])

  const update = useCallback((next) => {
    setMode(next)
    try {
      localStorage.setItem(KEY, next)
    } catch {
      /* the preference simply will not persist */
    }
    window.dispatchEvent(new CustomEvent(EVENT, { detail: next }))
  }, [])

  return [mode, update]
}
