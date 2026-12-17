import { useState } from 'react'
import { Link, useParams } from 'react-router-dom'
import { api } from '../lib/api'
import { useAuth } from '../lib/auth'
import { useAsync, useDocumentTitle } from '../lib/hooks'
import {
  CARD_STATUS,
  EVIDENCE,
  cardStatus,
  compact,
  longDate,
  placeOf,
  role as roleLabel,
  season as seasonLabel,
  timeAgo,
} from '../lib/labels'
import Prose from '../components/Prose'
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
  StatusBadge,
} from '../components/ui'

function EditModal({ card, onClose, onDone }) {
  const [form, setForm] = useState({
    title: card.title,
    summary: card.summary,
    body: card.body || '',
    evidenceLevel: card.evidenceLevel,
    status: card.status,
    applicableStates: card.applicableStates || '',
    applicableDistricts: card.applicableDistricts || '',
    climateNote: card.climateNote || '',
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
      const updated = await api.updateCard(card.id, form)
      onDone(updated)
    } catch (err) {
      setError(err.message)
      setBusy(false)
    }
  }

  return (
    <Modal
      title="Revise this card"
      sub="Every edit creates a new version with your note attached. Nothing is overwritten silently."
      onClose={onClose}
      wide
      footer={
        <>
          <button type="button" className="btn" onClick={onClose} disabled={busy}>
            Cancel
          </button>
          <button type="submit" form="edit-form" className="btn btn-primary" disabled={busy}>
            {busy ? 'Saving…' : 'Save new version'}
          </button>
        </>
      }
    >
      <form id="edit-form" className="stack" onSubmit={submit}>
        {error && <Notice kind="error">{error}</Notice>}

        <Field label="Title" htmlFor="e-title">
          <input id="e-title" className="input" value={form.title} onChange={set('title')} />
        </Field>

        <Field label="Summary" htmlFor="e-summary">
          <textarea
            id="e-summary"
            className="textarea"
            style={{ minHeight: 90 }}
            value={form.summary}
            onChange={set('summary')}
          />
        </Field>

        <Field label="Body" hint="Markdown supported." htmlFor="e-body">
          <textarea
            id="e-body"
            className="textarea"
            style={{ minHeight: 220 }}
            value={form.body}
            onChange={set('body')}
          />
        </Field>

        <div className="grid cols-2" style={{ gap: 14 }}>
          <Field label="States" htmlFor="e-states">
            <input
              id="e-states"
              className="input"
              value={form.applicableStates}
              onChange={set('applicableStates')}
            />
          </Field>
          <Field label="Districts" htmlFor="e-districts">
            <input
              id="e-districts"
              className="input"
              value={form.applicableDistricts}
              onChange={set('applicableDistricts')}
            />
          </Field>
        </div>

        <Field label="Climate and conditions note" htmlFor="e-climate">
          <input
            id="e-climate"
            className="input"
            value={form.climateNote}
            onChange={set('climateNote')}
          />
        </Field>

        <div className="grid cols-2" style={{ gap: 14 }}>
          <Field label="Evidence level" htmlFor="e-evidence">
            <select
              id="e-evidence"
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
          <Field
            label="Status"
            hint="Publishing requires at least one cited source."
            htmlFor="e-status"
          >
            <select id="e-status" className="select" value={form.status} onChange={set('status')}>
              {Object.entries(CARD_STATUS).map(([key, label]) => (
                <option key={key} value={key}>
                  {label}
                </option>
              ))}
            </select>
          </Field>
        </div>

        <Field
          label="What changed, and why"
          hint="This is what a future reader sees in the version history."
          htmlFor="e-note"
        >
          <input
            id="e-note"
            className="input"
            value={form.changeNote}
            onChange={set('changeNote')}
            placeholder="Added the measurement protocol; marked the soil claim unverified"
          />
        </Field>
      </form>
    </Modal>
  )
}

/**
 * Add a translation. The form is deliberately plain: the person doing this is a bilingual
 * contributor, not a localisation engineer, and the thing that matters is that the
 * original stays visible beside what they are writing.
 */
function TranslateModal({ card, languages, existing, onClose, onDone }) {
  const taken = new Set([card.language, ...existing.map((t) => t.language)])
  const available = languages.filter((l) => !taken.has(l.code))

  const [form, setForm] = useState({
    language: available[0]?.code || '',
    title: '',
    summary: '',
    body: '',
  })
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState(null)

  const set = (key) => (e) => setForm((f) => ({ ...f, [key]: e.target.value }))

  async function submit(e) {
    e.preventDefault()
    setBusy(true)
    setError(null)
    try {
      onDone(await api.addTranslation(card.id, { ...form, status: 'draft' }))
    } catch (err) {
      setError(err.message)
      setBusy(false)
    }
  }

  return (
    <Modal
      title="Translate this card"
      sub="It will be saved as a draft until a second speaker of the language reviews it."
      onClose={onClose}
      wide
      footer={
        <>
          <button type="button" className="btn" onClick={onClose} disabled={busy}>
            Cancel
          </button>
          <button
            type="submit"
            form="translate-form"
            className="btn btn-primary"
            disabled={busy || !form.language}
          >
            {busy ? 'Saving…' : 'Save translation'}
          </button>
        </>
      }
    >
      <form id="translate-form" className="stack" onSubmit={submit}>
        {error && <Notice kind="error">{error}</Notice>}

        {available.length === 0 ? (
          <Notice kind="warn">
            This card already exists in every language the platform currently carries.
          </Notice>
        ) : (
          <>
            <Field label="Language" htmlFor="t-lang">
              <select id="t-lang" className="select" value={form.language} onChange={set('language')}>
                {available.map((l) => (
                  <option key={l.code} value={l.code}>
                    {l.name} — {l.nativeName}
                  </option>
                ))}
              </select>
            </Field>

            <div className="inset">
              <p className="tiny dim" style={{ margin: 0 }}>
                Original title
              </p>
              <p className="small" style={{ margin: '3px 0 0' }}>
                {card.title}
              </p>
            </div>

            <Field label="Translated title" htmlFor="t-title">
              <input id="t-title" className="input" value={form.title} onChange={set('title')} required />
            </Field>

            <div className="inset">
              <p className="tiny dim" style={{ margin: 0 }}>
                Original summary
              </p>
              <p className="small" style={{ margin: '3px 0 0' }}>
                {card.summary}
              </p>
            </div>

            <Field
              label="Translated summary"
              hint="Translate the meaning, not the words. If a term has no equivalent, use the local word and explain it."
              htmlFor="t-summary"
            >
              <textarea
                id="t-summary"
                className="textarea"
                style={{ minHeight: 140 }}
                value={form.summary}
                onChange={set('summary')}
              />
            </Field>

            <Field
              label="Translated body (optional)"
              hint="The summary alone is already useful. A full body can come later."
              htmlFor="t-body"
            >
              <textarea
                id="t-body"
                className="textarea"
                style={{ minHeight: 160 }}
                value={form.body}
                onChange={set('body')}
              />
            </Field>
          </>
        )}
      </form>
    </Modal>
  )
}

export default function KnowledgeDetail() {
  const { id } = useParams()
  const { profile, signedIn, canModerate } = useAuth()
  const [showEdit, setShowEdit] = useState(false)
  const [showTranslate, setShowTranslate] = useState(false)
  const [activeLang, setActiveLang] = useState(null)
  const [busy, setBusy] = useState(false)

  const { data, error, loading, reload, setData } = useAsync(
    () =>
      Promise.all([api.card(id), api.translations(id), api.languages()]).then(
        ([card, translations, languages]) => ({ card, translations, languages }),
      ),
    [id],
  )
  useDocumentTitle(data?.card?.title)

  async function save() {
    setBusy(true)
    try {
      const result = await api.saveCard(id)
      setData((current) => ({ ...current, card: { ...current.card, saved: result.saved } }))
    } catch (err) {
      window.alert(err.message)
    } finally {
      setBusy(false)
    }
  }

  async function reviewTranslation(translation) {
    setBusy(true)
    try {
      const updated = await api.updateTranslation(translation.id, {
        language: translation.language,
        title: translation.title,
        summary: translation.summary,
        body: translation.body,
        status: 'published',
      })
      setData((current) => ({
        ...current,
        translations: current.translations.map((t) => (t.id === updated.id ? updated : t)),
      }))
    } catch (err) {
      window.alert(err.message)
    } finally {
      setBusy(false)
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

  const { card, translations, languages } = data
  const where = [card.applicableDistricts, card.applicableStates].filter(Boolean).join(', ')
  const evidenceInfo = EVIDENCE[card.evidenceLevel]
  const internalSources = card.sources?.filter((s) => s.sourceType === 'internal_post') || []
  const oralSources = card.sources?.filter((s) => s.sourceType === 'oral_record') || []
  const externalSources =
    card.sources?.filter(
      (s) => s.sourceType !== 'internal_post' && s.sourceType !== 'oral_record',
    ) || []

  const active = activeLang ? translations.find((t) => t.language === activeLang) : null
  const shownTitle = active?.title || card.title
  const shownSummary = active?.summary || card.summary
  const shownBody = active?.body || card.body
  const originalName =
    languages.find((l) => l.code === card.language)?.name || card.language.toUpperCase()

  return (
    <div className="wrap">
      <p className="small muted" style={{ marginBottom: 16 }}>
        <Link to="/knowledge">Knowledge base</Link> <span className="meta-sep">/</span>{' '}
        <span className="dim">{card.title}</span>
      </p>

      <div className="split">
        <article className="rise">
          <div className="row-wrap" style={{ marginBottom: 14 }}>
            <EvidenceBadge level={card.evidenceLevel} />
            <StatusBadge status={card.status} label={cardStatus(card.status)} />
            <span className="badge">Version {card.version}</span>
            {card.season && <span className="badge">{seasonLabel(card.season)}</span>}
          </div>

          {translations.length > 0 && (
            <div className="row-wrap" style={{ marginBottom: 16, gap: 8 }}>
              <span className="tiny dim row" style={{ gap: 5 }}>
                {Icons.globe(13)} Read in
              </span>
              <Chip as="button" active={!activeLang} onClick={() => setActiveLang(null)}>
                {originalName} · original
              </Chip>
              {translations.map((t) => (
                <Chip
                  key={t.id}
                  as="button"
                  active={activeLang === t.language}
                  onClick={() => setActiveLang(activeLang === t.language ? null : t.language)}
                >
                  {t.nativeName}
                  {t.status !== 'published' ? ' · draft' : ''}
                </Chip>
              ))}
            </div>
          )}

          <h1 lang={active ? active.language : card.language}>{shownTitle}</h1>

          {active && (
            <div style={{ margin: '16px 0 0' }}>
              <Notice kind={active.status === 'published' ? 'info' : 'warn'}>
                <span className="strong">Community translation.</span> Translated by{' '}
                {active.translatorHandle}
                {active.reviewedByHandle
                  ? `, reviewed by ${active.reviewedByHandle}.`
                  : ' and not yet reviewed by a second speaker — read it alongside the original.'}
                {active.status !== 'published' && !signedIn && ' '}
                {active.status !== 'published' &&
                  signedIn &&
                  profile?.handle !== active.translatorHandle && (
                    <>
                      {' '}
                      <button
                        type="button"
                        className="btn btn-sm"
                        style={{ marginTop: 8 }}
                        onClick={() => reviewTranslation(active)}
                        disabled={busy}
                      >
                        I read this language — mark it reviewed
                      </button>
                    </>
                  )}
              </Notice>
            </div>
          )}

          <p className="lead" style={{ marginTop: 16 }} lang={active ? active.language : card.language}>
            {shownSummary}
          </p>

          {card.status === 'under_review' && (
            <div style={{ margin: '20px 0' }}>
              <Notice kind="warn">
                <span className="strong">Held under review.</span> This card is published as a
                record of practice, not as a recommendation. Parts of it are explicitly marked as
                unverified until a source or local measurement is attached.
              </Notice>
            </div>
          )}

          {card.imageUrl && (
            <div className="card" style={{ margin: '24px 0' }}>
              <SmartImage src={card.imageUrl} alt={card.title} ratio="ratio-wide" />
            </div>
          )}

          {active && !active.body && (
            <Notice>
              Only the summary has been translated so far. The full card below is in{' '}
              {originalName}.
            </Notice>
          )}

          <Prose text={shownBody} />

          {card.tags?.length > 0 && (
            <div className="row-wrap" style={{ marginTop: 26 }}>
              {card.tags.map((tag) => (
                <Chip key={tag.slug} to={`/knowledge?tag=${tag.slug}`}>
                  <span className="chip-cat">{tag.category}</span>
                  {tag.name}
                </Chip>
              ))}
            </div>
          )}

          <div
            className="between"
            style={{ marginTop: 26, paddingTop: 18, borderTop: '1px solid var(--line)' }}
          >
            <div className="row-wrap" style={{ gap: 8 }}>
              <button
                type="button"
                className={`btn btn-sm${card.saved ? ' on' : ''}`}
                onClick={save}
                disabled={!signedIn || busy}
              >
                {Icons.bookmark(14)} {card.saved ? 'Saved' : 'Save'}
              </button>
              {card.status === 'published' && (
                <>
                  <a className="btn btn-sm" href={api.exportUrl(card.id, 'md')} download>
                    {Icons.download(14)} Markdown
                  </a>
                  <a className="btn btn-sm" href={api.exportUrl(card.id, 'json')} download>
                    {Icons.download(14)} JSON
                  </a>
                </>
              )}
              <span className="tiny dim row" style={{ gap: 5, paddingLeft: 4 }}>
                {Icons.clock(13)} {compact(card.viewCount)} views
              </span>
            </div>
            {signedIn && (
              <div className="row" style={{ gap: 8 }}>
                <button type="button" className="btn btn-sm" onClick={() => setShowTranslate(true)}>
                  {Icons.globe(14)} Translate
                </button>
                {canModerate && (
                  <button type="button" className="btn btn-sm" onClick={() => setShowEdit(true)}>
                    Revise this card
                  </button>
                )}
              </div>
            )}
          </div>

          {/* ---------- sources ---------- */}
          <section style={{ marginTop: 44 }}>
            <h2 style={{ fontSize: '1.25rem', marginBottom: 4 }}>Sources</h2>
            <p className="small muted">
              Anything stated above should be traceable. A card cannot be published without at
              least one source.
            </p>

            <div className="card card-pad stack" style={{ marginTop: 14 }}>
              {internalSources.map((source) => (
                <div key={source.id}>
                  <p className="eyebrow" style={{ marginBottom: 4 }}>
                    Community discussion
                  </p>
                  {source.postId ? (
                    <Link to={`/posts/${source.postId}`} className="small strong">
                      {source.postTitle || source.citation}
                    </Link>
                  ) : (
                    <span className="small">{source.citation}</span>
                  )}
                </div>
              ))}

              {oralSources.map((source) => (
                <div key={source.id}>
                  <p className="eyebrow" style={{ marginBottom: 4 }}>
                    Recorded account
                  </p>
                  <Link to={`/oral/${source.oralRecordId}`} className="small strong">
                    {source.postTitle || source.citation}
                  </Link>
                  <p className="tiny muted" style={{ margin: '3px 0 0' }}>
                    {source.citation}
                  </p>
                </div>
              ))}

              {externalSources.map((source) => (
                <div key={source.id}>
                  <p className="eyebrow" style={{ marginBottom: 4 }}>
                    External reference
                  </p>
                  <a
                    href={source.externalUrl}
                    target="_blank"
                    rel="noreferrer noopener"
                    className="small strong"
                  >
                    {source.externalUrl}
                  </a>
                </div>
              ))}

              {card.sources?.length === 0 && (
                <p className="small muted" style={{ margin: 0 }}>
                  No sources attached yet — which is why this card cannot be published.
                </p>
              )}
            </div>
          </section>

          {/* ---------- lineage ---------- */}
          <section style={{ marginTop: 40 }}>
            <h2 style={{ fontSize: '1.25rem', marginBottom: 4 }}>How this card came to exist</h2>
            <p className="small muted">
              Knowledge lineage: the path from one person&rsquo;s field observation to a reviewed
              card.
            </p>

            <div className="card card-pad" style={{ marginTop: 14 }}>
              <div className="lineage">
                {card.revisions
                  ?.slice()
                  .reverse()
                  .map((revision, index, arr) => (
                    <div className="lineage-step" key={revision.version}>
                      <div className="lineage-rail">
                        <span
                          className={`lineage-dot${index === arr.length - 1 ? ' filled' : ''}`}
                        />
                        {index < arr.length - 1 && <span className="lineage-line" />}
                      </div>
                      <div className="lineage-body">
                        <div className="row-wrap" style={{ gap: 7 }}>
                          <span className="small strong">Version {revision.version}</span>
                          <span className="tiny dim">
                            {revision.editorHandle} · {timeAgo(revision.createdAt)}
                          </span>
                        </div>
                        <div className="small muted">{revision.changeNote}</div>
                      </div>
                    </div>
                  ))}
              </div>
            </div>
          </section>
        </article>

        {/* ---------- sidebar ---------- */}
        <aside className="stack" style={{ gap: 22 }}>
          <div className="panel">
            <h4>Where this applies</h4>
            <dl className="kv" style={{ marginTop: 10, gridTemplateColumns: '92px minmax(0,1fr)' }}>
              <dt>Place</dt>
              <dd>{where || 'Not restricted'}</dd>
              {card.season && (
                <>
                  <dt>Season</dt>
                  <dd>{seasonLabel(card.season)}</dd>
                </>
              )}
              {card.climateNote && (
                <>
                  <dt>Conditions</dt>
                  <dd>{card.climateNote}</dd>
                </>
              )}
              <dt>Language</dt>
              <dd>{card.language === 'en' ? 'English' : card.language}</dd>
            </dl>
            <p className="tiny muted" style={{ margin: '12px 0 0' }}>
              A card that works in one agro-climatic zone can fail in the next. This block is
              here so you can judge whether it transfers to your conditions.
            </p>
          </div>

          {evidenceInfo && (
            <div className="panel">
              <h4 style={{ marginBottom: 8 }}>Evidence</h4>
              <EvidenceBadge level={card.evidenceLevel} />
              <p className="small muted" style={{ margin: '10px 0 0' }}>
                {evidenceInfo.desc}
              </p>
            </div>
          )}

          <div className="panel">
            <h4>Review</h4>
            <dl className="kv" style={{ marginTop: 10, gridTemplateColumns: '92px minmax(0,1fr)' }}>
              <dt>Status</dt>
              <dd>{cardStatus(card.status)}</dd>
              <dt>Version</dt>
              <dd>v{card.version}</dd>
              <dt>Last reviewed</dt>
              <dd>{card.lastReviewedAt ? longDate(card.lastReviewedAt) : 'Not yet reviewed'}</dd>
              <dt>Updated</dt>
              <dd>{timeAgo(card.updatedAt)}</dd>
            </dl>
          </div>

          {card.reviewedBy && (
            <div className="panel">
              <h4 style={{ marginBottom: 10 }}>Reviewed by</h4>
              <Link to={`/people/${card.reviewedBy.handle}`} className="row" style={{ gap: 10 }}>
                <Avatar profile={card.reviewedBy} size={38} />
                <span>
                  <span className="small strong" style={{ display: 'block' }}>
                    {card.reviewedBy.displayName}
                  </span>
                  <span className="tiny dim">
                    {roleLabel(card.reviewedBy.role)}
                    {placeOf(card.reviewedBy) ? ` · ${placeOf(card.reviewedBy)}` : ''}
                  </span>
                </span>
              </Link>
            </div>
          )}

          {card.createdBy && (
            <div className="panel">
              <h4 style={{ marginBottom: 10 }}>Distilled from the work of</h4>
              <Link to={`/people/${card.createdBy.handle}`} className="row" style={{ gap: 10 }}>
                <Avatar profile={card.createdBy} size={38} />
                <span>
                  <span className="small strong" style={{ display: 'block' }}>
                    {card.createdBy.displayName}
                  </span>
                  <span className="tiny dim">
                    {roleLabel(card.createdBy.role)}
                    {placeOf(card.createdBy) ? ` · ${placeOf(card.createdBy)}` : ''}
                  </span>
                </span>
              </Link>
            </div>
          )}

          <div className="panel">
            <h4 className="row" style={{ gap: 7 }}>
              {Icons.globe(15)} Languages
            </h4>
            <p className="small muted" style={{ margin: '6px 0 10px' }}>
              {translations.length === 0
                ? `This card exists only in ${originalName}. A card nobody in the district can read is not reaching the people whose knowledge it is.`
                : `Available in ${originalName} and ${translations.length} other ${
                    translations.length === 1 ? 'language' : 'languages'
                  }.`}
            </p>
            <div className="stack-sm">
              {translations.map((t) => (
                <div key={t.id} className="between">
                  <button
                    type="button"
                    className="small strong"
                    onClick={() => setActiveLang(t.language)}
                    style={{
                      background: 'none',
                      border: 0,
                      padding: 0,
                      cursor: 'pointer',
                      font: 'inherit',
                      color: 'var(--forest)',
                    }}
                  >
                    {t.nativeName}
                  </button>
                  <StatusBadge
                    status={t.status === 'published' ? 'published' : 'under_review'}
                    label={t.status === 'published' ? 'Reviewed' : 'Awaiting review'}
                  />
                </div>
              ))}
            </div>
            {signedIn && (
              <button
                type="button"
                className="btn btn-sm btn-block"
                style={{ marginTop: translations.length ? 12 : 0 }}
                onClick={() => setShowTranslate(true)}
              >
                Add a translation
              </button>
            )}
          </div>

          {card.status === 'published' && (
            <div className="panel">
              <h4 className="row" style={{ gap: 7 }}>
                {Icons.download(15)} Open knowledge
              </h4>
              <p className="small muted" style={{ margin: '6px 0 10px' }}>
                Take this with you. The export carries the applicability, evidence level,
                sources and attribution, so the context travels with the content.
              </p>
              <div className="row" style={{ gap: 8 }}>
                <a className="btn btn-sm" href={api.exportUrl(card.id, 'md')} download>
                  Markdown
                </a>
                <a className="btn btn-sm" href={api.exportUrl(card.id, 'json')} download>
                  JSON
                </a>
              </div>
            </div>
          )}

          {card.originPostId && (
            <div className="panel">
              <h4>The discussion behind it</h4>
              <p className="small muted" style={{ margin: '6px 0 10px' }}>
                The original thread is kept, not replaced. You can always read what people
                actually said.
              </p>
              <Link to={`/posts/${card.originPostId}`} className="btn btn-sm btn-block">
                Open the original discussion
              </Link>
            </div>
          )}
        </aside>
      </div>

      {showEdit && (
        <EditModal
          card={card}
          onClose={() => setShowEdit(false)}
          onDone={(updated) => {
            setData((current) => ({ ...current, card: updated }))
            setShowEdit(false)
          }}
        />
      )}

      {showTranslate && (
        <TranslateModal
          card={card}
          languages={languages}
          existing={translations}
          onClose={() => setShowTranslate(false)}
          onDone={(created) => {
            setData((current) => ({
              ...current,
              translations: [...current.translations, created],
            }))
            setActiveLang(created.language)
            setShowTranslate(false)
          }}
        />
      )}
    </div>
  )
}
