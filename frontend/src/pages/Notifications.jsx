import { Link, useNavigate } from 'react-router-dom'
import { api } from '../lib/api'
import { useAsync, useDocumentTitle } from '../lib/hooks'
import { notificationKind, timeAgo } from '../lib/labels'
import { Empty, ErrorState, Icons, Loading, SectionHead } from '../components/ui'

const ICON = {
  reply: Icons.comment,
  card_created: Icons.book,
  card_published: Icons.check,
  report_resolved: Icons.shield,
  translation_added: Icons.leaf,
}

export default function Notifications() {
  useDocumentTitle('Notifications')
  const navigate = useNavigate()
  const { data, error, loading, reload, setData } = useAsync(() => api.notifications(50), [])

  async function open(item) {
    if (!item.read) {
      try {
        await api.markNotificationRead(item.id)
        setData((list) => list.map((n) => (n.id === item.id ? { ...n, read: true } : n)))
        window.dispatchEvent(new CustomEvent('krishi:notifications-changed'))
      } catch {
        /* navigating matters more than the read flag */
      }
    }
    if (item.link) navigate(item.link)
  }

  async function markAll() {
    await api.markAllNotificationsRead()
    setData((list) => list.map((n) => ({ ...n, read: true })))
    window.dispatchEvent(new CustomEvent('krishi:notifications-changed'))
  }

  const unread = (data || []).filter((n) => !n.read).length

  return (
    <div className="wrap">
      <SectionHead
        as="h1"
        title="Notifications"
        sub="Deliberately quiet. You hear when someone answered your question, when your work became a knowledge card, or when a moderator decided on something you reported — not to pull you back into a feed."
        action={
          unread > 0 ? (
            <button type="button" className="btn btn-sm" onClick={markAll}>
              Mark all read
            </button>
          ) : null
        }
      />

      <div className="split">
        <div>
          {loading && <Loading />}
          {error && <ErrorState error={error} onRetry={reload} />}

          {data && data.length === 0 && (
            <Empty
              title="Nothing yet"
              action={
                <Link to="/explore" className="btn btn-primary btn-sm">
                  Find a question to answer
                </Link>
              }
            >
              Ask a question or reply to a thread, and you will hear back here when someone
              responds — even a season later.
            </Empty>
          )}

          {data && data.length > 0 && (
            <div className="card card-pad">
              {data.map((item, index) => {
                const Icon = ICON[item.kind] || Icons.bell
                return (
                  <button
                    key={item.id}
                    type="button"
                    onClick={() => open(item)}
                    className="comment rise"
                    style={{
                      animationDelay: `${Math.min(index, 8) * 40}ms`,
                      display: 'block',
                      width: '100%',
                      textAlign: 'left',
                      background: 'transparent',
                      border: 0,
                      borderBottom: '1px solid var(--line)',
                      cursor: 'pointer',
                      font: 'inherit',
                      color: 'inherit',
                    }}
                  >
                    <div className="row" style={{ gap: 12, alignItems: 'flex-start' }}>
                      <span
                        style={{
                          marginTop: 3,
                          color: item.read ? 'var(--ink-4)' : 'var(--forest)',
                          flexShrink: 0,
                        }}
                      >
                        {Icon(17)}
                      </span>
                      <div style={{ minWidth: 0, flex: 1 }}>
                        <div className="row-wrap" style={{ gap: 8 }}>
                          <span className="badge">{notificationKind(item.kind)}</span>
                          {!item.read && (
                            <span className="badge ev-community_confirmed">New</span>
                          )}
                          <span className="tiny dim">{timeAgo(item.createdAt)}</span>
                        </div>
                        <div
                          className="small"
                          style={{
                            marginTop: 6,
                            fontWeight: item.read ? 400 : 600,
                            color: 'var(--ink)',
                          }}
                        >
                          {item.title}
                        </div>
                        {item.body && (
                          <div className="small muted" style={{ marginTop: 2 }}>
                            {item.body}
                          </div>
                        )}
                        {item.actorHandle && (
                          <div className="tiny dim" style={{ marginTop: 4 }}>
                            from {item.actorHandle}
                          </div>
                        )}
                      </div>
                    </div>
                  </button>
                )
              })}
            </div>
          )}
        </div>

        <aside className="stack" style={{ gap: 22 }}>
          <div className="panel">
            <h4>What you are told about</h4>
            <ul className="small muted" style={{ margin: '8px 0 0', paddingLeft: '1.1em' }}>
              <li>Replies to your posts, and to threads you follow.</li>
              <li>Your post being distilled into a knowledge card.</li>
              <li>A card you authored passing review.</li>
              <li>A decision on something you reported.</li>
              <li>Someone translating a card you wrote.</li>
            </ul>
          </div>

          <div className="panel">
            <h4>Following</h4>
            <p className="small muted" style={{ margin: '6px 0 0' }}>
              You follow a thread automatically when you post it or reply to it, and you can
              follow any other thread from its page. This is what makes a question worth asking
              here: the answer may arrive a season later, and you will still hear it.
            </p>
          </div>
        </aside>
      </div>
    </div>
  )
}
