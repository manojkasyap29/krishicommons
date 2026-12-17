import { useState } from 'react'
import { useNavigate } from 'react-router-dom'
import { api } from '../lib/api'
import { useAuth } from '../lib/auth'
import { compact } from '../lib/labels'

/**
 * The vote control, in Reddit's pill shape but with one arrow rather than two.
 *
 * There is no downvote here and that is a product decision, not an omission. On a knowledge
 * commons a downvote is a way to bury an inconvenient field report, and the platform's
 * whole premise is that popularity is not truth — evidence labels and moderation do the
 * quality work. The arrow means "this was useful to me", and nothing else.
 */
export default function VotePill({ post, onChange, size = 'md' }) {
  const { signedIn } = useAuth()
  const navigate = useNavigate()
  const [state, setState] = useState({ voted: post.voted, upvotes: post.upvotes })
  const [busy, setBusy] = useState(false)

  async function toggle(e) {
    e.preventDefault()
    e.stopPropagation()

    if (!signedIn) {
      navigate('/signin')
      return
    }
    if (busy) return

    // Optimistic: the count moves immediately and rolls back if the call fails.
    const previous = state
    const next = {
      voted: !state.voted,
      upvotes: state.upvotes + (state.voted ? -1 : 1),
    }
    setState(next)
    setBusy(true)

    try {
      const result = await api.votePost(post.id)
      const settled = { voted: result.voted, upvotes: result.upvotes }
      setState(settled)
      onChange?.(settled)
    } catch {
      setState(previous)
    } finally {
      setBusy(false)
    }
  }

  const small = size === 'sm'

  return (
    <span className={`vote${state.voted ? ' voted' : ''}${small ? ' vote-sm' : ''}`}>
      <button
        type="button"
        className="vote-btn"
        onClick={toggle}
        aria-pressed={state.voted}
        aria-label={
          state.voted ? 'Remove your useful vote' : 'Mark this as useful'
        }
        title={signedIn ? 'Useful' : 'Sign in to vote'}
      >
        <svg
          width={small ? 13 : 15}
          height={small ? 13 : 15}
          viewBox="0 0 24 24"
          fill="none"
          stroke="currentColor"
          strokeWidth="2"
          strokeLinecap="round"
          strokeLinejoin="round"
          aria-hidden="true"
        >
          <path d="M12 19V6" />
          <path d="M6 12l6-6 6 6" />
        </svg>
      </button>
      <span className="vote-count">{compact(state.upvotes)}</span>
    </span>
  )
}
