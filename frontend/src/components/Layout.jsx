import { useCallback, useEffect, useState } from 'react'
import { Link, NavLink, Outlet, useLocation, useNavigate } from 'react-router-dom'
import { api } from '../lib/api'
import { useAuth } from '../lib/auth'
import { useAsync } from '../lib/hooks'
import { applyTheme, readTheme } from '../lib/theme'
import { Avatar, BrandMark, Icons } from './ui'
import { InstallPrompt, OfflineBanner } from './AppStatus'

/* ---------- navigation model ---------- */

const PRIMARY = [
  { to: '/', label: 'Home', icon: Icons.home, end: true },
  { to: '/ask', label: 'Ask', icon: Icons.search },
  { to: '/explore', label: 'Discussions', icon: Icons.comment },
  { to: '/communities', label: 'Communities', icon: Icons.users },
]

const KNOWLEDGE = [
  { to: '/knowledge', label: 'Knowledge base', icon: Icons.book },
  { to: '/oral', label: 'Oral archive', icon: Icons.mic },
  { to: '/glossary', label: 'Local terms', icon: Icons.globe },
  { to: '/gaps', label: 'Knowledge gaps', icon: Icons.gap },
]

const NETWORK = [
  { to: '/organisations', label: 'Organisations', icon: Icons.building },
  { to: '/moderation', label: 'Moderation', icon: Icons.shield },
  { to: '/about', label: 'About the commons', icon: Icons.info },
]

/* ---------- sidebar ---------- */

function SideLink({ item, onNavigate }) {
  return (
    <NavLink
      to={item.to}
      end={item.end}
      onClick={onNavigate}
      className={({ isActive }) => (isActive ? 'side-link active' : 'side-link')}
    >
      {item.icon ? item.icon(18) : null}
      <span style={{ minWidth: 0, overflow: 'hidden', textOverflow: 'ellipsis' }}>
        {item.label}
      </span>
    </NavLink>
  )
}

function SideGroup({ title, children, defaultOpen = true }) {
  const [open, setOpen] = useState(defaultOpen)
  return (
    <div className="side-group">
      {title && (
        <button type="button" className="side-head" onClick={() => setOpen((o) => !o)}>
          <span>{title}</span>
          <span className={`side-chevron${open ? '' : ' closed'}`}>{Icons.chevron(14)}</span>
        </button>
      )}
      {open && <div className="stack-sm" style={{ gap: 1 }}>{children}</div>}
    </div>
  )
}

function Sidebar({ open, onNavigate }) {
  const { signedIn, profile } = useAuth()
  const { data: communities } = useAsync(() => api.communities(), [])

  const domains = (communities || []).filter((c) => c.type === 'domain').slice(0, 8)
  const places = (communities || []).filter((c) => c.type === 'geography').slice(0, 4)

  return (
    <nav className="sidebar" data-open={open ? 'true' : 'false'} aria-label="Sections">
      <SideGroup>
        {PRIMARY.map((item) => (
          <SideLink key={item.to} item={item} onNavigate={onNavigate} />
        ))}
      </SideGroup>

      <SideGroup title="Knowledge">
        {KNOWLEDGE.map((item) => (
          <SideLink key={item.to} item={item} onNavigate={onNavigate} />
        ))}
      </SideGroup>

      {signedIn && (
        <SideGroup title="Yours">
          <SideLink item={{ to: '/saved', label: 'Saved', icon: Icons.bookmark }} onNavigate={onNavigate} />
          <SideLink
            item={{ to: '/notifications', label: 'Notifications', icon: Icons.bell }}
            onNavigate={onNavigate}
          />
          <SideLink
            item={{ to: `/people/${profile.handle}`, label: 'Your profile', icon: Icons.user }}
            onNavigate={onNavigate}
          />
        </SideGroup>
      )}

      {domains.length > 0 && (
        <SideGroup title="Domains">
          {domains.map((c) => (
            <SideLink
              key={c.slug}
              item={{ to: `/c/${c.slug}`, label: c.name, icon: Icons.leaf }}
              onNavigate={onNavigate}
            />
          ))}
        </SideGroup>
      )}

      {places.length > 0 && (
        <SideGroup title="Places" defaultOpen={false}>
          {places.map((c) => (
            <SideLink
              key={c.slug}
              item={{ to: `/c/${c.slug}`, label: c.name, icon: Icons.pin }}
              onNavigate={onNavigate}
            />
          ))}
        </SideGroup>
      )}

      <SideGroup title="The commons">
        {NETWORK.map((item) => (
          <SideLink key={item.to} item={item} onNavigate={onNavigate} />
        ))}
      </SideGroup>

      <p className="side-note">
        Demo build. Any identifier signs you in. Content carries evidence labels and is not
        official agricultural advice.
      </p>
    </nav>
  )
}

/* ---------- top bar pieces ---------- */

function HeaderSearch() {
  const [q, setQ] = useState('')
  const navigate = useNavigate()

  return (
    <form
      className="topbar-search"
      role="search"
      onSubmit={(e) => {
        e.preventDefault()
        if (q.trim().length >= 2) navigate(`/search?q=${encodeURIComponent(q.trim())}`)
      }}
    >
      <span className="search-icon">{Icons.search(16)}</span>
      <input
        className="search-input"
        type="search"
        value={q}
        onChange={(e) => setQ(e.target.value)}
        placeholder="Search knowledge, discussions and local terms"
        aria-label="Search the commons"
      />
    </form>
  )
}

function NotificationBell() {
  const [unread, setUnread] = useState(0)
  const location = useLocation()
  const { signedIn } = useAuth()

  const refresh = useCallback(async () => {
    if (!signedIn) {
      setUnread(0)
      return
    }
    try {
      const result = await api.unreadCount()
      setUnread(result.unread)
    } catch {
      setUnread(0)
    }
  }, [signedIn])

  useEffect(() => {
    refresh()
  }, [refresh, location.pathname])

  useEffect(() => {
    const handler = () => refresh()
    window.addEventListener('krishi:notifications-changed', handler)
    return () => window.removeEventListener('krishi:notifications-changed', handler)
  }, [refresh])

  if (!signedIn) return null

  return (
    <NavLink
      to="/notifications"
      className={({ isActive }) => (isActive ? 'icon-btn on' : 'icon-btn')}
      aria-label={unread > 0 ? `Notifications, ${unread} unread` : 'Notifications'}
    >
      {Icons.bell(19)}
      {unread > 0 && (
        <span
          style={{
            minWidth: 17,
            height: 17,
            padding: '0 4px',
            borderRadius: 'var(--pill)',
            background: 'var(--accent)',
            color: 'var(--accent-ink)',
            fontSize: '0.64rem',
            fontWeight: 600,
            display: 'inline-flex',
            alignItems: 'center',
            justifyContent: 'center',
          }}
        >
          {unread > 9 ? '9+' : unread}
        </span>
      )}
    </NavLink>
  )
}

function ThemeToggle() {
  const [theme, setTheme] = useState(() =>
    typeof document === 'undefined'
      ? 'dark'
      : document.documentElement.getAttribute('data-theme') || readTheme(),
  )

  function toggle() {
    const next = theme === 'dark' ? 'light' : 'dark'
    setTheme(next)
    applyTheme(next)
  }

  return (
    <button
      type="button"
      className="icon-btn"
      onClick={toggle}
      aria-label={theme === 'dark' ? 'Switch to the light theme' : 'Switch to the dark theme'}
      title={theme === 'dark' ? 'Light theme' : 'Dark theme'}
    >
      {theme === 'dark' ? Icons.sun(19) : Icons.moon(19)}
    </button>
  )
}

/* ---------- layout ---------- */

export default function Layout() {
  const { profile, signedIn, signOut } = useAuth()
  const navigate = useNavigate()
  const location = useLocation()
  const [navOpen, setNavOpen] = useState(false)

  useEffect(() => {
    setNavOpen(false)
  }, [location.pathname])

  return (
    <div className="shell">
      <header className="topbar">
        <div className="topbar-inner">
          <button
            type="button"
            className="icon-btn nav-toggle"
            onClick={() => setNavOpen((o) => !o)}
            aria-label="Sections"
            aria-expanded={navOpen}
          >
            {Icons.menu(20)}
          </button>

          <Link to="/" className="brand">
            <BrandMark size={30} />
            <span className="brand-text">
              Krishi Commons
              <span className="brand-sub">Agricultural knowledge commons</span>
            </span>
          </Link>

          <HeaderSearch />

          <div className="topbar-actions">
            <ThemeToggle />
            <NotificationBell />

            {signedIn ? (
              <>
                <Link to="/new" className="icon-btn" title="Contribute">
                  {Icons.plus(19)}
                  <span className="sr-only">Contribute</span>
                </Link>
                <Link
                  to={`/people/${profile.handle}`}
                  className="icon-btn"
                  title={profile.displayName}
                >
                  <Avatar profile={profile} size={28} />
                </Link>
                <button
                  type="button"
                  className="btn btn-sm"
                  onClick={() => {
                    signOut()
                    navigate('/')
                  }}
                >
                  Sign out
                </button>
              </>
            ) : (
              <Link to="/signin" className="btn btn-primary btn-sm">
                Sign in
              </Link>
            )}
          </div>
        </div>
      </header>

      <OfflineBanner />

      <div className="app">
        {navOpen && (
          <button
            type="button"
            className="scrim-nav"
            aria-label="Close sections"
            onClick={() => setNavOpen(false)}
          />
        )}
        <Sidebar open={navOpen} onNavigate={() => setNavOpen(false)} />

        <main className="main">
          <div className="wrap">
            <InstallPrompt />
          </div>
          <Outlet />

          <footer className="footer">
            <div className="wrap">
              <div className="grid cols-4">
                <div>
                  <h4>The commons</h4>
                  <Link to="/about">What this is</Link>
                  <Link to="/about#principles">Principles</Link>
                  <Link to="/about#evidence">Evidence labels</Link>
                  <Link to="/moderation">Moderation</Link>
                </div>
                <div>
                  <h4>Explore</h4>
                  <Link to="/explore">All discussions</Link>
                  <Link to="/knowledge">Knowledge base</Link>
                  <Link to="/oral">Oral archive</Link>
                  <Link to="/gaps">What we do not know yet</Link>
                </div>
                <div>
                  <h4>Domains</h4>
                  <Link to="/c/horticulture">Horticulture</Link>
                  <Link to="/c/fisheries">Fisheries &amp; aquaculture</Link>
                  <Link to="/c/dairy-livestock">Dairy &amp; livestock</Link>
                  <Link to="/c/home-growing">Home &amp; terrace growing</Link>
                </div>
                <div>
                  <h4>Policy</h4>
                  <Link to="/about#privacy">Privacy &amp; location</Link>
                  <Link to="/about#rules">Content policy</Link>
                  <Link to="/about#grievance">Grievance officer</Link>
                  <Link to="/about#open">Open knowledge</Link>
                </div>
              </div>

              <p className="footer-note">
                Krishi Commons is a demonstration build. Authentication is in demo mode — any
                identifier signs you in. Content is held with evidence labels and is not official
                agricultural advice; for anything urgent, contact your local KVK or agriculture
                officer. Photographs are from Unsplash.
              </p>
            </div>
          </footer>
        </main>
      </div>
    </div>
  )
}
