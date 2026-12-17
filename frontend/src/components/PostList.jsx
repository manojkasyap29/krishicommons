import { Link } from 'react-router-dom'
import { useViewMode } from '../lib/viewMode'
import { useOnVisible } from '../lib/hooks'
import { compact, placeOf, season as seasonLabel, timeAgo } from '../lib/labels'
import PostMedia from './PostMedia'
import VotePill from './VotePill'
import { Chip, EvidenceBadge, Icons, SmartImage, TypeBadge } from './ui'

/* ---------- view toggle ---------- */

export function ViewToggle() {
  const [mode, setMode] = useViewMode()

  return (
    <div className="view-toggle" role="group" aria-label="Feed density">
      <button
        type="button"
        className={`view-btn${mode === 'card' ? ' on' : ''}`}
        onClick={() => setMode('card')}
        aria-pressed={mode === 'card'}
        title="Card view"
      >
        {Icons.layoutCard(15)}
        <span className="view-label">Card</span>
      </button>
      <button
        type="button"
        className={`view-btn${mode === 'compact' ? ' on' : ''}`}
        onClick={() => setMode('compact')}
        aria-pressed={mode === 'compact'}
        title="Compact view"
      >
        {Icons.layoutList(15)}
        <span className="view-label">Compact</span>
      </button>
    </div>
  )
}

/* ---------- shared bits ---------- */

function CommentPill({ post, small = false }) {
  return (
    <Link to={`/posts/${post.id}`} className={`act-pill${small ? ' act-sm' : ''}`}>
      {Icons.comment(small ? 13 : 14)}
      <span>{compact(post.commentCount)}</span>
      {!small && (
        <span className="act-word">
          {post.commentCount === 1 ? 'reply' : 'replies'}
        </span>
      )}
    </Link>
  )
}

function CardBadge({ post, small = false }) {
  if (!post.knowledgeCardId) return null
  return (
    <Link
      to={`/knowledge/${post.knowledgeCardId}`}
      className={`act-pill act-card${small ? ' act-sm' : ''}`}
      title="A knowledge card was distilled from this discussion"
    >
      {Icons.book(small ? 13 : 14)}
      {!small && <span className="act-word">In the knowledge base</span>}
    </Link>
  )
}

/* ---------- compact row ---------- */

function CompactRow({ post, index }) {
  return (
    <article
      className="feed-item compact rise"
      style={{ animationDelay: `${Math.min(index, 10) * 24}ms` }}
    >
      <VotePill post={post} size="sm" />

      {post.imageUrl && (
        <Link to={`/posts/${post.id}`} className="feed-thumb-sm" aria-hidden="true" tabIndex={-1}>
          <SmartImage src={post.imageUrl} alt="" ratio="" />
        </Link>
      )}

      <div className="feed-main">
        <Link to={`/posts/${post.id}`} className="feed-title compact-title">
          {post.title}
        </Link>
        <div className="feed-meta">
          <Link to={`/c/${post.community?.slug}`}>{post.community?.name}</Link>
          <span className="meta-sep">·</span>
          <Link to={`/people/${post.author?.handle}`}>{post.author?.displayName}</Link>
          <span className="meta-sep">·</span>
          <span>{timeAgo(post.createdAt)}</span>
          <span className="meta-sep">·</span>
          <span>{compact(post.commentCount)} replies</span>
          <EvidenceBadge level={post.evidenceLevel} withDot={false} />
          <CardBadge post={post} small />
        </div>
      </div>
    </article>
  )
}

/* ---------- card row ---------- */

function CardRow({ post, index }) {
  const hasMedia = Boolean(post.imageUrl)

  return (
    <article
      className={`feed-item${hasMedia ? ' has-media' : ''} rise`}
      style={{ animationDelay: `${Math.min(index, 8) * 32}ms` }}
    >
      {/* Attribution first, as on Reddit: which community, from whom, how long ago. */}
      <div className="feed-head">
        <Link to={`/c/${post.community?.slug}`} className="feed-community">
          {post.community?.name}
        </Link>
        <span className="meta-sep">·</span>
        <Link to={`/people/${post.author?.handle}`}>{post.author?.displayName}</Link>
        {placeOf(post.author) && (
          <>
            <span className="meta-sep">·</span>
            <span>{placeOf(post.author)}</span>
          </>
        )}
        <span className="meta-sep">·</span>
        <span>{timeAgo(post.createdAt)}</span>
      </div>

      <Link to={`/posts/${post.id}`} className="feed-title">
        {post.title}
      </Link>

      <div className="feed-badges">
        <TypeBadge type={post.type} />
        <EvidenceBadge level={post.evidenceLevel} />
        {post.season && <span className="badge">{seasonLabel(post.season)}</span>}
      </div>

      {/*
        With media the body is reduced to a single teaser line so the photograph leads and
        the card stays scannable; the full text lives on the post page. Without media the
        excerpt has to carry the card, so it gets more room.
      */}
      {post.body && (
        <p className={`feed-teaser ${hasMedia ? 'clamp-1' : 'clamp-3'}`}>{post.body}</p>
      )}

      {hasMedia && (
        <Link to={`/posts/${post.id}`} className="feed-media-link">
          <PostMedia post={post} />
        </Link>
      )}

      {post.tags?.length > 0 && (
        <div className="row-wrap feed-tags">
          {post.tags.slice(0, 4).map((tag) => (
            <Chip key={tag.slug} to={`/explore?tag=${tag.slug}`}>
              {tag.name}
            </Chip>
          ))}
          {post.tags.length > 4 && <span className="tiny dim">+{post.tags.length - 4}</span>}
        </div>
      )}

      <div className="feed-actions">
        <VotePill post={post} />
        <CommentPill post={post} />
        <CardBadge post={post} />
        <Link to={`/posts/${post.id}`} className="act-pill act-open">
          Read the full post
        </Link>
      </div>
    </article>
  )
}

/* ---------- public API ---------- */

export function PostRow({ post, index = 0, view }) {
  const [mode] = useViewMode()
  const resolved = view || mode
  return resolved === 'compact' ? (
    <CompactRow post={post} index={index} />
  ) : (
    <CardRow post={post} index={index} />
  )
}

export default function PostList({ posts, view }) {
  const [mode] = useViewMode()
  const resolved = view || mode

  return (
    <div className={`feed${resolved === 'compact' ? ' feed-compact' : ''}`}>
      {posts.map((post, index) => (
        <PostRow key={post.id} post={post} index={index} view={resolved} />
      ))}
    </div>
  )
}

/**
 * A feed that keeps going.
 *
 * The sentinel sits below the last row and asks for the next batch when it comes into
 * view — with a generous margin, so the request goes out while it is still well below
 * the fold and the posts have arrived before the reader reaches them.
 *
 * When there is genuinely nothing left it says so once, quietly, rather than leaving a
 * spinner that never resolves.
 */
export function InfiniteFeed({
  posts,
  view,
  hasMore,
  loadingMore,
  onLoadMore,
  endNote = 'That is everything here for now.',
}) {
  const sentinelRef = useOnVisible(onLoadMore, { enabled: hasMore && !loadingMore })

  return (
    <>
      <PostList posts={posts} view={view} />

      {hasMore && (
        <div ref={sentinelRef} className="feed-sentinel" aria-hidden={!loadingMore}>
          {loadingMore && (
            <>
              <span className="feed-spinner" />
              <span className="small muted">Loading more</span>
            </>
          )}
        </div>
      )}

      {!hasMore && posts.length > 0 && (
        <p className="feed-end small muted">{endNote}</p>
      )}
    </>
  )
}
