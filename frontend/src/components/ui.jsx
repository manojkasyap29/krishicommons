import { useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import { EVIDENCE, POST_TYPES, initials } from '../lib/labels'

/* ---------- badges ---------- */

export function EvidenceBadge({ level, withDot = true }) {
  const info = EVIDENCE[level]
  if (!info) return null
  return (
    <span className={`badge ev-${level}`} title={info.desc}>
      {withDot && <span className="badge-dot" aria-hidden="true" />}
      {info.label}
    </span>
  )
}

export function TypeBadge({ type }) {
  const info = POST_TYPES[type]
  return <span className="badge type-badge">{info?.label || type}</span>
}

export function StatusBadge({ status, label }) {
  return <span className={`badge status-${status}`}>{label || status}</span>
}

export function Chip({ children, to, active, as = 'span', ...rest }) {
  const className = `chip${active ? ' on' : ''}`
  if (to) {
    return (
      <Link to={to} className={className} {...rest}>
        {children}
      </Link>
    )
  }
  if (as === 'button') {
    return (
      <button type="button" className={className} {...rest}>
        {children}
      </button>
    )
  }
  return (
    <span className={className} {...rest}>
      {children}
    </span>
  )
}

export function TagChip({ tag, to }) {
  return (
    <Chip to={to}>
      <span className="chip-cat">{tag.category}</span>
      {tag.name}
    </Chip>
  )
}

/* ---------- avatar ---------- */

export function Avatar({ profile, size = 34 }) {
  const label = profile?.displayName || profile?.handle || '?'
  return (
    <span
      className={`avatar${size >= 56 ? ' avatar-lg' : ''}`}
      style={{ width: size, height: size, fontSize: Math.max(11, Math.round(size * 0.36)) }}
      aria-hidden="true"
    >
      {initials(label)}
    </span>
  )
}

/* ---------- images ---------- */

/**
 * Images fade in once decoded, so a slow connection shows a calm placeholder
 * instead of a half-painted photo. A failed load leaves the placeholder.
 */
export function SmartImage({ src, alt, ratio = 'ratio-card', className = '' }) {
  const [loaded, setLoaded] = useState(false)
  const [failed, setFailed] = useState(false)

  useEffect(() => {
    setLoaded(false)
    setFailed(false)
  }, [src])

  if (!src || failed) {
    return <div className={`media ${ratio} ${className}`} aria-hidden="true" />
  }

  return (
    <div className={`media ${ratio} ${className}`}>
      <img
        src={src}
        alt={alt || ''}
        loading="lazy"
        decoding="async"
        className={loaded ? 'loaded' : ''}
        onLoad={() => setLoaded(true)}
        onError={() => setFailed(true)}
      />
    </div>
  )
}

/* ---------- states ---------- */

export function Loading({ label = 'Loading' }) {
  return (
    <>
      <div className="progress" role="status" aria-label={label} />
      <div className="stack" style={{ paddingTop: 8 }}>
        {[0, 1, 2].map((i) => (
          <div key={i} className="card card-pad">
            <div className="skeleton sk-line" style={{ width: '32%' }} />
            <div className="skeleton sk-line" style={{ width: '78%', height: 18 }} />
            <div className="skeleton sk-line" style={{ width: '96%' }} />
            <div className="skeleton sk-line" style={{ width: '64%', marginBottom: 0 }} />
          </div>
        ))}
      </div>
    </>
  )
}

export function Empty({ title, children, action }) {
  return (
    <div className="empty fade">
      <h3>{title}</h3>
      {children && <p className="small" style={{ marginBottom: action ? 16 : 0 }}>{children}</p>}
      {action}
    </div>
  )
}

export function Notice({ kind = 'info', children }) {
  const cls = kind === 'warn' ? 'notice notice-warn' : kind === 'error' ? 'notice notice-err' : 'notice'
  return <div className={cls}>{children}</div>
}

export function ErrorState({ error, onRetry }) {
  return (
    <div className="stack">
      <Notice kind="error">{error?.message || 'Something went wrong.'}</Notice>
      {onRetry && (
        <div>
          <button type="button" className="btn btn-sm" onClick={onRetry}>
            Try again
          </button>
        </div>
      )}
    </div>
  )
}

/* ---------- structure ---------- */

export function SectionHead({ title, sub, action, as: Tag = 'h2' }) {
  return (
    <div className="section-head">
      <div>
        <Tag>{title}</Tag>
        {sub && <p>{sub}</p>}
      </div>
      {action}
    </div>
  )
}

export function Field({ label, hint, error, children, htmlFor }) {
  return (
    <div className="field">
      {label && (
        <label className="label" htmlFor={htmlFor}>
          {label}
        </label>
      )}
      {hint && <span className="hint">{hint}</span>}
      {children}
      {error && <span className="err">{error}</span>}
    </div>
  )
}

/* ---------- modal ---------- */

export function Modal({ title, sub, onClose, children, footer, wide = false }) {
  useEffect(() => {
    const onKey = (e) => {
      if (e.key === 'Escape') onClose?.()
    }
    document.addEventListener('keydown', onKey)
    const previous = document.body.style.overflow
    document.body.style.overflow = 'hidden'
    return () => {
      document.removeEventListener('keydown', onKey)
      document.body.style.overflow = previous
    }
  }, [onClose])

  return (
    <div
      className="scrim"
      role="dialog"
      aria-modal="true"
      aria-label={title}
      onMouseDown={(e) => {
        if (e.target === e.currentTarget) onClose?.()
      }}
    >
      <div className="modal" style={wide ? { maxWidth: 820 } : undefined}>
        <div className="modal-head">
          <div>
            <h3>{title}</h3>
            {sub && (
              <p className="small muted" style={{ margin: '4px 0 0' }}>
                {sub}
              </p>
            )}
          </div>
          <button type="button" className="btn btn-quiet btn-sm" onClick={onClose}>
            Close
          </button>
        </div>
        <div className="modal-body">{children}</div>
        {footer && <div className="modal-foot">{footer}</div>}
      </div>
    </div>
  )
}

/* ---------- icons (thin, consistent stroke) ---------- */

const icon = (paths, size = 16) => (
  <svg
    width={size}
    height={size}
    viewBox="0 0 24 24"
    fill="none"
    stroke="currentColor"
    strokeWidth="1.6"
    strokeLinecap="round"
    strokeLinejoin="round"
    aria-hidden="true"
  >
    {paths}
  </svg>
)

export const Icons = {
  search: (s) => icon(<><circle cx="11" cy="11" r="7" /><path d="M20 20l-3.5-3.5" /></>, s),
  play: (s) => icon(<path d="M8 5.5v13l11-6.5z" />, s),
  soundOn: (s) => icon(
    <><path d="M11 5L6 9H3v6h3l5 4z" /><path d="M16.5 8.5a5 5 0 0 1 0 7" /></>, s),
  soundOff: (s) => icon(
    <><path d="M11 5L6 9H3v6h3l5 4z" /><path d="M17 9l4 6M21 9l-4 6" /></>, s),
  up: (s) => icon(<path d="M12 19V5M5 12l7-7 7 7" />, s),
  comment: (s) => icon(<path d="M21 11.5a8.4 8.4 0 0 1-9 8.4 9 9 0 0 1-3.3-.6L3 21l1.8-5A8.4 8.4 0 1 1 21 11.5z" />, s),
  bookmark: (s) => icon(<path d="M19 21l-7-5-7 5V5a2 2 0 0 1 2-2h10a2 2 0 0 1 2 2z" />, s),
  book: (s) => icon(<><path d="M4 19.5A2.5 2.5 0 0 1 6.5 17H20" /><path d="M6.5 2H20v20H6.5A2.5 2.5 0 0 1 4 19.5v-15A2.5 2.5 0 0 1 6.5 2z" /></>, s),
  flag: (s) => icon(<><path d="M4 15s1-1 4-1 5 2 8 2 4-1 4-1V4s-1 1-4 1-5-2-8-2-4 1-4 1z" /><path d="M4 22v-7" /></>, s),
  check: (s) => icon(<path d="M20 6L9 17l-5-5" />, s),
  arrow: (s) => icon(<path d="M5 12h14M13 6l6 6-6 6" />, s),
  leaf: (s) => icon(<><path d="M11 20A7 7 0 0 1 4 13c0-5 4-9 16-9 0 10-4 14-9 14z" /><path d="M4 20c2-6 6-9 11-10" /></>, s),
  shield: (s) => icon(<><path d="M12 22s8-4 8-10V5l-8-3-8 3v7c0 6 8 10 8 10z" /><path d="M9 12l2 2 4-4" /></>, s),
  users: (s) => icon(<><circle cx="9" cy="8" r="3.2" /><path d="M2.5 21a6.5 6.5 0 0 1 13 0" /><path d="M16 8.2a3.2 3.2 0 0 1 0 6" /><path d="M17.5 21h4a5.5 5.5 0 0 0-3-4.9" /></>, s),
  image: (s) => icon(<><rect x="3" y="4" width="18" height="16" rx="2" /><circle cx="9" cy="10" r="1.6" /><path d="M21 16l-5-4-9 8" /></>, s),
  clock: (s) => icon(<><circle cx="12" cy="12" r="9" /><path d="M12 7v5l3.5 2" /></>, s),
  pin: (s) => icon(<><path d="M12 21s7-6 7-11a7 7 0 1 0-14 0c0 5 7 11 7 11z" /><circle cx="12" cy="10" r="2.4" /></>, s),
  bell: (s) => icon(<><path d="M18 8.5a6 6 0 1 0-12 0c0 6-2 7-2 7h16s-2-1-2-7" /><path d="M10.5 20.5a2 2 0 0 0 3 0" /></>, s),
  globe: (s) => icon(<><circle cx="12" cy="12" r="9" /><path d="M3 12h18" /><path d="M12 3a15 15 0 0 1 0 18A15 15 0 0 1 12 3z" /></>, s),
  download: (s) => icon(<><path d="M12 3v12" /><path d="M7 11l5 5 5-5" /><path d="M4 21h16" /></>, s),
  mic: (s) => icon(<><rect x="9" y="3" width="6" height="11" rx="3" /><path d="M5 11a7 7 0 0 0 14 0" /><path d="M12 18v3" /></>, s),
  gap: (s) => icon(<><path d="M12 3v7" /><path d="M12 14v7" /><circle cx="12" cy="12" r="1.3" /><path d="M4 7h4" /><path d="M16 7h4" /><path d="M4 17h4" /><path d="M16 17h4" /></>, s),
  building: (s) => icon(<><rect x="4" y="3" width="16" height="18" rx="2" /><path d="M9 7h2M13 7h2M9 11h2M13 11h2M9 15h2M13 15h2" /></>, s),
  home: (s) => icon(<><path d="M4 10.5L12 4l8 6.5" /><path d="M6 10v10h12V10" /></>, s),
  compass: (s) => icon(<><circle cx="12" cy="12" r="9" /><path d="M15.5 8.5l-2 5-5 2 2-5z" /></>, s),
  menu: (s) => icon(<><path d="M4 7h16M4 12h16M4 17h16" /></>, s),
  plus: (s) => icon(<><path d="M12 5v14M5 12h14" /></>, s),
  sun: (s) => icon(<><circle cx="12" cy="12" r="4" /><path d="M12 2v2M12 20v2M2 12h2M20 12h2M4.9 4.9l1.4 1.4M17.7 17.7l1.4 1.4M19.1 4.9l-1.4 1.4M6.3 17.7l-1.4 1.4" /></>, s),
  moon: (s) => icon(<path d="M20 14.5A8.5 8.5 0 0 1 9.5 4a8.5 8.5 0 1 0 10.5 10.5z" />, s),
  info: (s) => icon(<><circle cx="12" cy="12" r="9" /><path d="M12 11v5" /><circle cx="12" cy="7.8" r="0.9" fill="currentColor" stroke="none" /></>, s),
  chevron: (s) => icon(<path d="M6 9l6 6 6-6" />, s),
  user: (s) => icon(<><circle cx="12" cy="8" r="3.6" /><path d="M4.5 20a7.5 7.5 0 0 1 15 0" /></>, s),
  layoutCard: (s) => icon(<><rect x="3" y="4" width="18" height="7" rx="1.5" /><rect x="3" y="13" width="18" height="7" rx="1.5" /></>, s),
  layoutList: (s) => icon(<><path d="M4 6h16M4 12h16M4 18h16" /></>, s),
}

/* ---------- brand mark ---------- */

export function BrandMark({ size = 28 }) {
  return (
    <svg
      className="brand-mark"
      width={size}
      height={size}
      viewBox="0 0 32 32"
      fill="none"
      aria-hidden="true"
    >
      <rect x="0.6" y="0.6" width="30.8" height="30.8" rx="7" stroke="var(--line-2)" strokeWidth="1.2" />
      <path d="M16 25V11" stroke="var(--link)" strokeWidth="1.6" strokeLinecap="round" />
      <path
        d="M16 15.5c-3.6 0-5.8-1.9-5.8-5.5 3.9 0 5.8 1.8 5.8 5.5z"
        fill="var(--link)"
        fillOpacity="0.65"
      />
      <path
        d="M16 19.5c3.6 0 5.8-1.9 5.8-5.5-3.9 0-5.8 1.8-5.8 5.5z"
        fill="var(--link)"
      />
      <path d="M11 25h10" stroke="var(--wheat)" strokeWidth="1.6" strokeLinecap="round" />
    </svg>
  )
}

