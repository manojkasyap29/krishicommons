import { useEffect, useState } from 'react'
import { Icons } from './ui'

/**
 * Install affordance and offline indicator.
 *
 * Both stay out of the way: a single quiet line, never a modal. The offline banner
 * matters most — connectivity in the districts this is built for is intermittent, and a
 * reader needs to know whether what they are looking at is current or cached.
 */

export function OfflineBanner() {
  const [online, setOnline] = useState(
    typeof navigator === 'undefined' ? true : navigator.onLine,
  )

  useEffect(() => {
    const up = () => setOnline(true)
    const down = () => setOnline(false)
    window.addEventListener('online', up)
    window.addEventListener('offline', down)
    return () => {
      window.removeEventListener('online', up)
      window.removeEventListener('offline', down)
    }
  }, [])

  if (online) return null

  return (
    <div
      style={{
        background: 'var(--surface-3)',
        borderBottom: '1px solid var(--line-2)',
        padding: '7px 0',
      }}
      role="status"
    >
      <div className="wrap">
        <span className="small row" style={{ gap: 7, color: 'var(--ink-2)' }}>
          {Icons.clock(14)} You are offline. Saved items and pages you have already opened are
          still readable; anything new will not load.
        </span>
      </div>
    </div>
  )
}

export function InstallPrompt() {
  const [deferred, setDeferred] = useState(null)
  const [dismissed, setDismissed] = useState(() => {
    try {
      return localStorage.getItem('krishi.install-dismissed') === '1'
    } catch {
      return false
    }
  })

  useEffect(() => {
    const handler = (event) => {
      event.preventDefault()
      setDeferred(event)
    }
    window.addEventListener('beforeinstallprompt', handler)
    const installed = () => setDeferred(null)
    window.addEventListener('appinstalled', installed)
    return () => {
      window.removeEventListener('beforeinstallprompt', handler)
      window.removeEventListener('appinstalled', installed)
    }
  }, [])

  if (!deferred || dismissed) return null

  function dismiss() {
    setDismissed(true)
    try {
      localStorage.setItem('krishi.install-dismissed', '1')
    } catch {
      /* private browsing — it will simply ask again */
    }
  }

  return (
    <div className="panel" style={{ marginBottom: 24 }}>
      <div className="between" style={{ gap: 14, flexWrap: 'wrap' }}>
        <div style={{ minWidth: 0 }}>
          <h4 className="row" style={{ gap: 7 }}>
            {Icons.download(15)} Install this on your phone
          </h4>
          <p className="small muted" style={{ margin: '5px 0 0' }}>
            It installs from the browser — no app store — and saved knowledge cards stay
            readable when you have no signal.
          </p>
        </div>
        <div className="row" style={{ gap: 8, flexShrink: 0 }}>
          <button
            type="button"
            className="btn btn-primary btn-sm"
            onClick={async () => {
              deferred.prompt()
              try {
                await deferred.userChoice
              } finally {
                setDeferred(null)
              }
            }}
          >
            Install
          </button>
          <button type="button" className="btn btn-quiet btn-sm" onClick={dismiss}>
            Not now
          </button>
        </div>
      </div>
    </div>
  )
}
