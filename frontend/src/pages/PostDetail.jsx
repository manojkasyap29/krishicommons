import { useMemo, useState } from 'react'
import { Link, useNavigate, useParams } from 'react-router-dom'
import { api } from '../lib/api'
import { useAuth } from '../lib/auth'
import { useAsync, useDocumentTitle } from '../lib/hooks'
import {
  EVIDENCE,
  REPORT_REASONS,
  SIGNALS,
  compact,
  longDate,
  placeOf,
  role as roleLabel,
  season as seasonLabel,
  signal as signalLabel,
  timeAgo,
  verification as verificationLabel,
} from '../lib/labels'
import PostMedia from '../components/PostMedia'
import Prose from '../components/Prose'
import VotePill from '../components/VotePill'
import {
  Avatar,
  Chip,
  ErrorState,
  EvidenceBadge,
  Field,
  Icons,
  Loading,
  Modal,
  Notice,
  SmartImage,
  TypeBadge,
} from '../components/ui'

/* ---------- comments ---------- */

function CommentNode({ comment, children, onVote, signedIn, busyId }) {
  return (
    <div className="comment">
      <div className="between" style={{ alignItems: 'flex-start' }}>
        <div className="row" style={{ gap: 10, alignItems: 'flex-start' }}>
          <Avatar profile={comment.author} size={32} />
          <div>
            <div className="row-wrap" style={{ gap: 7 }}>
              <Link to={`/people/${comment.author?.handle}`} className="small strong">
                {comment.author?.displayName}
              </Link>
              <span className="tiny dim">{roleLabel(comment.author?.role)}</span>
              {comment.author?.verificationLevel === 'document_verified' && (
                <span className="badge ev-expert_reviewed">
                  {Icons.check(11)} Verified
                </span>
              )}
              {comment.signal && (
                <span className="badge ev-community_confirmed">{signalLabel(comment.signal)}</span>
              )}
            </div>
            <div className="tiny dim">
              {placeOf(comment.author)}
              {placeOf(comment.author) ? ' · ' : ''}
              {timeAgo(comment.createdAt)}
            </div>
          </div>
        </div>

        <button
          type="button"
          className={`btn btn-sm${comment.voted ? ' on' : ''}`}
          onClick={() => onVote(comment.id)}
          disabled={!signedIn || busyId === comment.id}
          title={signedIn ? 'Mark this reply as useful' : 'Sign in to vote'}
        >
          {Icons.up(13)} {compact(comment.upvotes)}
        </button>
      </div>

      <div className="comment-body">{comment.body}</div>

      {children?.length > 0 && (
        <div className="comment-nested" style={{ marginTop: 8 }}>
          {children}
        </div>
      )}
    </div>
  )
}

/* ---------- convert to knowledge card ---------- */

function ConvertModal({ post, onClose, onDone }) {
  const [form, setForm] = useState({
    title: post.title,
    summary: '',
    body: post.body || '',
    applicableStates: post.author?.state || '',
    applicableDistricts: post.author?.district || '',
    climateNote: '',
    season: post.season || '',
    evidenceLevel: 'community_confirmed',
    status: 'under_review',
    externalSources: '',
    changeNote: '',
  })
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState(null)

  const set = (key) => (e) => setForm((f) => ({ ...f, [key]: e.target.value }))

  async function submit(e) {
    e.preventDefault()
    setBusy(true)
    setError(null)
    try {
      const card = await api.convertToCard(post.id, {
        ...form,
        tags: post.tags?.map((t) => t.slug) || [],
        externalSources: form.externalSources
          .split('\n')
          .map((s) => s.trim())
          .filter(Boolean),
      })
      onDone(card)
    } catch (err) {
      setError(err.message)
      setBusy(false)
    }
  }

  return (
    <Modal
      title="Turn this discussion into a knowledge card"
      sub="This is the step that makes the commons durable: the thread stays, and a cited, versioned card is created from it."
      onClose={onClose}
      wide
      footer={
        <>
          <button type="button" className="btn" onClick={onClose} disabled={busy}>
            Cancel
          </button>
          <button type="submit" form="convert-form" className="btn btn-primary" disabled={busy}>
            {busy ? 'Creating…' : 'Create card'}
          </button>
        </>
      }
    >
      <form id="convert-form" className="stack" onSubmit={submit}>
        {error && <Notice kind="error">{error}</Notice>}

        <Notice>
          The originating discussion is cited automatically, so any claim on the card can be
          traced back to the field note it came from.
        </Notice>

        <Field label="Card title" htmlFor="c-title">
          <input id="c-title" className="input" value={form.title} onChange={set('title')} required />
        </Field>

        <Field
          label="Summary"
          hint="One paragraph a reader can act on without opening the full card."
          htmlFor="c-summary"
        >
          <textarea
            id="c-summary"
            className="textarea"
            style={{ minHeight: 90 }}
            value={form.summary}
            onChange={set('summary')}
            required
            placeholder="State the finding and the condition it holds under."
          />
        </Field>

        <Field
          label="Card body"
          hint="Markdown: ## headings, - lists, | tables |, **bold**."
          htmlFor="c-body"
        >
          <textarea
            id="c-body"
            className="textarea"
            style={{ minHeight: 200 }}
            value={form.body}
            onChange={set('body')}
          />
        </Field>

        <div className="grid cols-2" style={{ gap: 14 }}>
          <Field label="Applies to states" htmlFor="c-states">
            <input
              id="c-states"
              className="input"
              value={form.applicableStates}
              onChange={set('applicableStates')}
              placeholder="Karnataka"
            />
          </Field>
          <Field label="Applies to districts" htmlFor="c-districts">
            <input
              id="c-districts"
              className="input"
              value={form.applicableDistricts}
              onChange={set('applicableDistricts')}
              placeholder="Kolar"
            />
          </Field>
        </div>

        <Field
          label="Climate and conditions note"
          hint="What was true where this was observed — the reader needs it to judge whether it transfers."
          htmlFor="c-climate"
        >
          <input
            id="c-climate"
            className="input"
            value={form.climateNote}
            onChange={set('climateNote')}
            placeholder="Semi-arid, borewell irrigated, 33 °C days with cool nights"
          />
        </Field>

        <div className="grid cols-3" style={{ gap: 14 }}>
          <Field label="Season" htmlFor="c-season">
            <select id="c-season" className="select" value={form.season} onChange={set('season')}>
              <option value="">Not season specific</option>
              <option value="kharif">Kharif</option>
              <option value="rabi">Rabi</option>
              <option value="zaid">Zaid</option>
              <option value="perennial">Perennial</option>
              <option value="year_round">Year round</option>
            </select>
          </Field>
          <Field label="Evidence level" htmlFor="c-evidence">
            <select
              id="c-evidence"
              className="select"
              value={form.evidenceLevel}
              onChange={set('evidenceLevel')}
            >
              {Object.entries(EVIDENCE).map(([key, info]) => (
                <option key={key} value={key}>
                  {info.label}
                </option>
              ))}
            </select>
          </Field>
          <Field label="Status" htmlFor="c-status">
            <select id="c-status" className="select" value={form.status} onChange={set('status')}>
              <option value="under_review">Under review</option>
              <option value="draft">Draft</option>
              <option value="published">Published</option>
            </select>
          </Field>
        </div>

        <Field
          label="External sources"
          hint="One URL per line — a paper, or an official recommendation. Required before publishing."
          htmlFor="c-sources"
        >
          <textarea
            id="c-sources"
            className="textarea"
            style={{ minHeight: 70 }}
            value={form.externalSources}
            onChange={set('externalSources')}
          />
        </Field>

        <Field label="Why this card is being created" htmlFor="c-note">
          <input
            id="c-note"
            className="input"
            value={form.changeNote}
            onChange={set('changeNote')}
            placeholder="Recorded in the first revision"
          />
        </Field>
      </form>
    </Modal>
  )
}

/* ---------- report ---------- */

function ReportModal({ post, onClose }) {
  const [reason, setReason] = useState('misinformation')
  const [details, setDetails] = useState('')
  const [busy, setBusy] = useState(false)
  const [done, setDone] = useState(false)
  const [error, setError] = useState(null)

  async function submit(e) {
    e.preventDefault()
    setBusy(true)
    setError(null)
    try {
      await api.report({
        targetType: 'post',
        targetId: post.id,
        targetLabel: post.title,
        reason,
        details,
      })
      setDone(true)
    } catch (err) {
      setError(err.message)
    } finally {
      setBusy(false)
    }
  }

  return (
    <Modal
      title={done ? 'Report received' : 'Report this post'}
      sub={done ? undefined : 'Reports go to this community’s moderators, with your handle attached.'}
      onClose={onClose}
      footer={
        done ? (
          <button type="button" className="btn btn-primary" onClick={onClose}>
            Done
          </button>
        ) : (
          <>
            <button type="button" className="btn" onClick={onClose} disabled={busy}>
              Cancel
            </button>
            <button type="submit" form="report-form" className="btn btn-danger" disabled={busy}>
              {busy ? 'Sending…' : 'Submit report'}
            </button>
          </>
        )
      }
    >
      {done ? (
        <p className="small muted" style={{ margin: 0 }}>
          A moderator will review it. You can follow the outcome on the{' '}
          <Link to="/moderation">moderation queue</Link>, which is open for anyone to read —
          moderation decisions on a commons should not be invisible.
        </p>
      ) : (
        <form id="report-form" className="stack" onSubmit={submit}>
          {error && <Notice kind="error">{error}</Notice>}
          <Field label="Reason">
            <div className="choices">
              {Object.entries(REPORT_REASONS).map(([key, label]) => (
                <button
                  type="button"
                  key={key}
                  className={`choice${reason === key ? ' on' : ''}`}
                  onClick={() => setReason(key)}
                >
                  <span className="choice-title">{label}</span>
                </button>
              ))}
            </div>
          </Field>
          <Field label="What should the moderator know?" htmlFor="r-details">
            <textarea
              id="r-details"
              className="textarea"
              style={{ minHeight: 100 }}
              value={details}
              onChange={(e) => setDetails(e.target.value)}
              placeholder="Be specific. What is wrong, and what makes you confident?"
            />
          </Field>
        </form>
      )}
    </Modal>
  )
}

/* ---------- page ---------- */

export default function PostDetail() {
  const { id } = useParams()
  const { profile, signedIn, canModerate } = useAuth()
  const navigate = useNavigate()

  const [reply, setReply] = useState('')
  const [replySignal, setReplySignal] = useState('')
  const [posting, setPosting] = useState(false)
  const [replyError, setReplyError] = useState(null)
  const [voteBusy, setVoteBusy] = useState(null)
  const [showReport, setShowReport] = useState(false)
  const [showConvert, setShowConvert] = useState(false)

  const { data, error, loading, reload, setData } = useAsync(
    () =>
      Promise.all([api.post(id), api.comments(id)]).then(([post, comments]) => ({
        post,
        comments,
      })),
    [id],
  )

  useDocumentTitle(data?.post?.title)

  const tree = useMemo(() => {
    const list = data?.comments || []
    const roots = list.filter((c) => !c.parentCommentId)
    const childrenOf = (parentId) => list.filter((c) => c.parentCommentId === parentId)
    return { roots, childrenOf }
  }, [data])

  async function votePost() {
    setVoteBusy('post')
    try {
      const result = await api.votePost(id)
      setData((current) => ({
        ...current,
        post: { ...current.post, upvotes: result.upvotes, voted: result.voted },
      }))
    } catch (err) {
      window.alert(err.message)
    } finally {
      setVoteBusy(null)
    }
  }

  async function savePost() {
    setVoteBusy('save')
    try {
      const result = await api.savePost(id)
      setData((current) => ({ ...current, post: { ...current.post, saved: result.saved } }))
    } catch (err) {
      window.alert(err.message)
    } finally {
      setVoteBusy(null)
    }
  }

  async function followPost() {
    setVoteBusy('follow')
    try {
      const result = await api.followPost(id)
      setData((current) => ({
        ...current,
        post: { ...current.post, following: result.following },
      }))
    } catch (err) {
      window.alert(err.message)
    } finally {
      setVoteBusy(null)
    }
  }

  async function voteComment(commentId) {
    setVoteBusy(commentId)
    try {
      const result = await api.voteComment(commentId)
      setData((current) => ({
        ...current,
        comments: current.comments.map((c) =>
          c.id === commentId ? { ...c, upvotes: result.upvotes, voted: result.voted } : c,
        ),
      }))
    } catch (err) {
      window.alert(err.message)
    } finally {
      setVoteBusy(null)
    }
  }

  async function submitReply(e) {
    e.preventDefault()
    if (!reply.trim()) return
    setPosting(true)
    setReplyError(null)
    try {
      const created = await api.addComment(id, {
        body: reply,
        signal: replySignal || undefined,
      })
      setData((current) => ({
        ...current,
        comments: [...current.comments, created],
        post: { ...current.post, commentCount: current.post.commentCount + 1 },
      }))
      setReply('')
      setReplySignal('')
    } catch (err) {
      setReplyError(err.message)
    } finally {
      setPosting(false)
    }
  }

  if (loading) {
    return (
      <div className="wrap">
        <Loading />
      </div>
    )
  }
  if (error) {
    return (
      <div className="wrap">
        <ErrorState error={error} onRetry={reload} />
      </div>
    )
  }

  const { post } = data
  const evidenceInfo = EVIDENCE[post.evidenceLevel]

  return (
    <div className="wrap">
      <div className="split">
        <article className="rise">
          <div className="row-wrap" style={{ marginBottom: 12 }}>
            <TypeBadge type={post.type} />
            <EvidenceBadge level={post.evidenceLevel} />
            <Link to={`/c/${post.community?.slug}`} className="badge">
              {post.community?.name}
            </Link>
            {post.knowledgeCardId && (
              <Link to={`/knowledge/${post.knowledgeCardId}`} className="badge status-published">
                {Icons.book(12)} A knowledge card came from this
              </Link>
            )}
          </div>

          <h1>{post.title}</h1>

          <div className="between" style={{ margin: '18px 0 22px' }}>
            <div className="row" style={{ gap: 11 }}>
              <Avatar profile={post.author} size={40} />
              <div>
                <Link to={`/people/${post.author?.handle}`} className="small strong">
                  {post.author?.displayName}
                </Link>
                <div className="tiny dim">
                  {roleLabel(post.author?.role)}
                  {placeOf(post.author) ? ` · ${placeOf(post.author)}` : ''} ·{' '}
                  {verificationLabel(post.author?.verificationLevel)}
                </div>
              </div>
            </div>
            <div className="tiny dim" style={{ textAlign: 'right' }}>
              <div>Posted {timeAgo(post.createdAt)}</div>
              {post.observedOn && <div>Observed {longDate(post.observedOn)}</div>}
            </div>
          </div>

          {post.imageUrl && (
            <div style={{ marginBottom: 24 }}>
              <PostMedia post={post} size="detail" />
            </div>
          )}

          <Prose text={post.body} />

          {post.tags?.length > 0 && (
            <div className="row-wrap" style={{ marginTop: 26 }}>
              {post.tags.map((tag) => (
                <Chip key={tag.slug} to={`/explore?tag=${tag.slug}`}>
                  <span className="chip-cat">{tag.category}</span>
                  {tag.name}
                </Chip>
              ))}
            </div>
          )}

          <div className="between" style={{ marginTop: 26, paddingTop: 18, borderTop: '1px solid var(--line)' }}>
            <div className="row-wrap" style={{ gap: 8 }}>
              <VotePill
                post={post}
                onChange={(next) =>
                  setData((current) => ({
                    ...current,
                    post: { ...current.post, upvotes: next.upvotes, voted: next.voted },
                  }))
                }
              />
              <button
                type="button"
                className={`btn btn-sm${post.saved ? ' on' : ''}`}
                onClick={savePost}
                disabled={!signedIn || voteBusy === 'save'}
              >
                {Icons.bookmark(14)} {post.saved ? 'Saved' : 'Save'}
              </button>
              <button
                type="button"
                className={`btn btn-sm${post.following ? ' on' : ''}`}
                onClick={followPost}
                disabled={!signedIn || voteBusy === 'follow'}
                title={
                  signedIn
                    ? 'Hear about new replies, even a season later'
                    : 'Sign in to follow this thread'
                }
              >
                {Icons.bell(14)} {post.following ? 'Following' : 'Follow'}
              </button>
              <button
                type="button"
                className="btn btn-sm"
                onClick={() => (signedIn ? setShowReport(true) : navigate('/signin'))}
              >
                {Icons.flag(14)} Report
              </button>
            </div>

            {canModerate && !post.knowledgeCardId && (
              <button type="button" className="btn btn-primary btn-sm" onClick={() => setShowConvert(true)}>
                {Icons.book(14)} Distil into a knowledge card
              </button>
            )}
          </div>

          <section style={{ marginTop: 40 }}>
            <h2 style={{ fontSize: '1.3rem', marginBottom: 4 }}>
              {post.commentCount} {post.commentCount === 1 ? 'reply' : 'replies'}
            </h2>
            <p className="small muted">
              Replies that confirm or contradict a result are what move a post from one
              person&rsquo;s experience towards something the community can rely on.
            </p>

            {signedIn ? (
              <form className="card card-pad stack" onSubmit={submitReply} style={{ margin: '18px 0 8px' }}>
                {replyError && <Notice kind="error">{replyError}</Notice>}
                <Field label="Your reply" htmlFor="reply">
                  <textarea
                    id="reply"
                    className="textarea"
                    value={reply}
                    onChange={(e) => setReply(e.target.value)}
                    placeholder="Say where you are and what conditions you saw this in. Specifics help more than agreement."
                  />
                </Field>
                <Field
                  label="Add a signal (optional)"
                  hint="More precise than an upvote, and it tells the next reader something an upvote cannot."
                >
                  <div className="row-wrap">
                    {Object.entries(SIGNALS).map(([key, label]) => (
                      <Chip
                        key={key}
                        as="button"
                        active={replySignal === key}
                        onClick={() => setReplySignal(replySignal === key ? '' : key)}
                      >
                        {label}
                      </Chip>
                    ))}
                  </div>
                </Field>
                <div>
                  <button type="submit" className="btn btn-primary" disabled={posting || !reply.trim()}>
                    {posting ? 'Posting…' : 'Post reply'}
                  </button>
                </div>
              </form>
            ) : (
              <div style={{ margin: '18px 0' }}>
                <Notice>
                  <Link to="/signin">Sign in</Link> to reply. Reading stays open to everyone.
                </Notice>
              </div>
            )}

            <div className="card card-pad">
              {tree.roots.length === 0 ? (
                <p className="small muted" style={{ margin: 0 }}>
                  No replies yet.
                </p>
              ) : (
                tree.roots.map((comment) => (
                  <CommentNode
                    key={comment.id}
                    comment={comment}
                    onVote={voteComment}
                    signedIn={signedIn}
                    busyId={voteBusy}
                  >
                    {tree.childrenOf(comment.id).map((child) => (
                      <CommentNode
                        key={child.id}
                        comment={child}
                        onVote={voteComment}
                        signedIn={signedIn}
                        busyId={voteBusy}
                      />
                    ))}
                  </CommentNode>
                ))
              )}
            </div>
          </section>
        </article>

        <aside className="stack" style={{ gap: 22 }}>
          <div className="panel">
            <h4>Local context</h4>
            <dl className="kv" style={{ marginTop: 10, gridTemplateColumns: '96px minmax(0,1fr)' }}>
              <dt>Community</dt>
              <dd>
                <Link to={`/c/${post.community?.slug}`}>{post.community?.name}</Link>
              </dd>
              <dt>Place</dt>
              <dd>{placeOf(post.author) || 'Not stated'}</dd>
              {post.season && (
                <>
                  <dt>Season</dt>
                  <dd>{seasonLabel(post.season)}</dd>
                </>
              )}
              {post.observedOn && (
                <>
                  <dt>Observed</dt>
                  <dd>{longDate(post.observedOn)}</dd>
                </>
              )}
              <dt>Views</dt>
              <dd>{compact(post.viewCount)}</dd>
            </dl>
          </div>

          {evidenceInfo && (
            <div className="panel">
              <h4 style={{ marginBottom: 8 }}>What this evidence label means</h4>
              <EvidenceBadge level={post.evidenceLevel} />
              <p className="small muted" style={{ margin: '10px 0 0' }}>
                {evidenceInfo.desc}
              </p>
            </div>
          )}

          <div className="panel">
            <h4>Before you act on this</h4>
            <p className="small muted" style={{ margin: '6px 0 0' }}>
              This is community knowledge, not official advice. For a pest outbreak, an animal
              health emergency, or anything involving chemicals near harvest, talk to your local
              KVK or agriculture officer first.
            </p>
          </div>
        </aside>
      </div>

      {showReport && <ReportModal post={post} onClose={() => setShowReport(false)} />}
      {showConvert && (
        <ConvertModal
          post={post}
          onClose={() => setShowConvert(false)}
          onDone={(card) => navigate(`/knowledge/${card.id}`)}
        />
      )}
    </div>
  )
}
