import { useState } from 'react'
import { Link, useNavigate, useParams } from 'react-router-dom'
import { api } from '../lib/api'
import { useAuth } from '../lib/auth'
import { useAsync, useDocumentTitle } from '../lib/hooks'
import { EVIDENCE, longDate } from '../lib/labels'
import AudioPlayer, { formatDuration } from '../components/AudioPlayer'
import {
  Chip,
  ErrorState,
  Field,
  Icons,
  Loading,
  Modal,
  Notice,
} from '../components/ui'

function DistilModal({ record, onClose, onDone }) {
  const [form, setForm] = useState({
    title: record.title,
    summary: '',
    body: record.translation || record.transcript || '',
    applicableStates: record.state || '',
    applicableDistricts: record.district || '',
    climateNote: '',
    season: '',
    evidenceLevel: 'field_experience',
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
      const card = await api.convertOralToCard(record.id, {
        ...form,
        tags: record.tags?.map((t) => t.slug) || [],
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
      title="Distil this account into a knowledge card"
      sub="The recording stays, and the card cites it — so a reader can always go and hear the person who said it."
      onClose={onClose}
      wide
      footer={
        <>
          <button type="button" className="btn" onClick={onClose} disabled={busy}>
            Cancel
          </button>
          <button type="submit" form="distil-form" className="btn btn-primary" disabled={busy}>
            {busy ? 'Creating…' : 'Create card'}
          </button>
        </>
      }
    >
      <form id="distil-form" className="stack" onSubmit={submit}>
        {error && <Notice kind="error">{error}</Notice>}

        <Notice>
          The citation will credit <span className="strong">{record.speakerName}</span>, not the
          contributor who made the recording. The knowledge belongs to the person who held it.
        </Notice>

        <Field label="Card title" htmlFor="d-title">
          <input id="d-title" className="input" value={form.title} onChange={set('title')} required />
        </Field>

        <Field
          label="Summary"
          hint="What a reader can act on, and the conditions it holds under."
          htmlFor="d-summary"
        >
          <textarea
            id="d-summary"
            className="textarea"
            style={{ minHeight: 100 }}
            value={form.summary}
            onChange={set('summary')}
            required
          />
        </Field>

        <Field
          label="Card body"
          hint="Pre-filled from the translation. Edit it into guidance; do not simply paste the whole transcript."
          htmlFor="d-body"
        >
          <textarea
            id="d-body"
            className="textarea"
            style={{ minHeight: 200 }}
            value={form.body}
            onChange={set('body')}
          />
        </Field>

        <div className="grid cols-2" style={{ gap: 14 }}>
          <Field label="Applies to states" htmlFor="d-states">
            <input
              id="d-states"
              className="input"
              value={form.applicableStates}
              onChange={set('applicableStates')}
            />
          </Field>
          <Field label="Applies to districts" htmlFor="d-districts">
            <input
              id="d-districts"
              className="input"
              value={form.applicableDistricts}
              onChange={set('applicableDistricts')}
            />
          </Field>
        </div>

        <div className="grid cols-2" style={{ gap: 14 }}>
          <Field
            label="Evidence level"
            hint="Inherited practice is field experience until something measures it."
            htmlFor="d-evidence"
          >
            <select
              id="d-evidence"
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
          <Field label="Status" htmlFor="d-status">
            <select id="d-status" className="select" value={form.status} onChange={set('status')}>
              <option value="under_review">Under review</option>
              <option value="draft">Draft</option>
              <option value="published">Published</option>
            </select>
          </Field>
        </div>

        <Field label="What this card records, and why" htmlFor="d-note">
          <input
            id="d-note"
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

export default function OralRecordDetail() {
  const { id } = useParams()
  const { signedIn, canModerate } = useAuth()
  const navigate = useNavigate()
  const [view, setView] = useState('original')
  const [distilling, setDistilling] = useState(false)

  const { data, error, loading, reload } = useAsync(() => api.oralRecord(id), [id])
  useDocumentTitle(data?.title)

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

  const record = data
  const showingTranslation = view === 'translation' && record.translation
  const text = showingTranslation ? record.translation : record.transcript
  const where = [record.district, record.state].filter(Boolean).join(', ')

  return (
    <div className="wrap">
      <p className="small muted" style={{ marginBottom: 16 }}>
        <Link to="/oral">Oral archive</Link> <span className="meta-sep">/</span>{' '}
        <span className="dim">{record.speakerName}</span>
      </p>

      <div className="split">
        <article className="rise">
          <div className="row-wrap" style={{ marginBottom: 14 }}>
            <span className="badge">{Icons.mic(11)} Oral account</span>
            <span className="badge">{record.nativeName}</span>
            {record.durationSeconds > 0 && (
              <span className="badge">{formatDuration(record.durationSeconds)}</span>
            )}
            {record.knowledgeCardId && (
              <Link to={`/knowledge/${record.knowledgeCardId}`} className="badge status-published">
                {Icons.book(11)} A knowledge card came from this
              </Link>
            )}
          </div>

          <h1>{record.title}</h1>

          {record.summary && (
            <p className="lead" style={{ marginTop: 14 }}>
              {record.summary}
            </p>
          )}

          <div style={{ margin: '24px 0' }}>
            <AudioPlayer
              src={record.audioUrl}
              durationHint={record.durationSeconds}
              label={`${record.speakerName} speaking`}
            />
          </div>

          <div className="between" style={{ marginBottom: 14, flexWrap: 'wrap', gap: 10 }}>
            <h2 style={{ fontSize: '1.2rem' }}>
              {showingTranslation ? 'Translation' : `In ${record.languageName}`}
            </h2>
            {record.translation && (
              <div className="row-wrap" style={{ gap: 8 }}>
                <span className="tiny dim row" style={{ gap: 5 }}>
                  {Icons.globe(13)} Read in
                </span>
                <Chip as="button" active={view === 'original'} onClick={() => setView('original')}>
                  {record.nativeName}
                </Chip>
                <Chip
                  as="button"
                  active={view === 'translation'}
                  onClick={() => setView('translation')}
                >
                  English
                </Chip>
              </div>
            )}
          </div>

          <div
            className="card card-pad"
            lang={showingTranslation ? record.translationLanguage : record.language}
          >
            <p
              className="prose"
              style={{ whiteSpace: 'pre-wrap', margin: 0, fontSize: '1.02rem' }}
            >
              {text || 'No transcript has been added yet.'}
            </p>
          </div>

          {showingTranslation && (
            <p className="tiny muted" style={{ marginTop: 10 }}>
              This is a translation. Where a word had no equivalent, the original term was kept.
              The {record.languageName} transcript above is the primary record.
            </p>
          )}

          {record.tags?.length > 0 && (
            <div className="row-wrap" style={{ marginTop: 24 }}>
              {record.tags.map((tag) => (
                <Chip key={tag.slug} to={`/explore?tag=${tag.slug}`}>
                  <span className="chip-cat">{tag.category}</span>
                  {tag.name}
                </Chip>
              ))}
            </div>
          )}

          {canModerate && !record.knowledgeCardId && (
            <div
              className="between"
              style={{ marginTop: 26, paddingTop: 18, borderTop: '1px solid var(--line)' }}
            >
              <span className="small muted" style={{ maxWidth: 420 }}>
                If this account holds something others could act on, distil it into a cited
                knowledge card.
              </span>
              <button
                type="button"
                className="btn btn-primary btn-sm"
                onClick={() => setDistilling(true)}
              >
                {Icons.book(14)} Distil into a card
              </button>
            </div>
          )}
        </article>

        <aside className="stack" style={{ gap: 22 }}>
          <div className="panel">
            <h4>The speaker</h4>
            <p className="small strong" style={{ margin: '8px 0 2px' }}>
              {record.speakerName}
            </p>
            {record.speakerRole && (
              <p className="tiny dim" style={{ margin: 0 }}>
                {record.speakerRole}
              </p>
            )}
            {where && (
              <p className="tiny dim row" style={{ gap: 5, margin: '4px 0 0' }}>
                {Icons.pin(12)} {where}
              </p>
            )}
            {record.speakerContext && (
              <p className="small muted" style={{ margin: '10px 0 0' }}>
                {record.speakerContext}
              </p>
            )}
          </div>

          <div className="panel">
            <h4 className="row" style={{ gap: 7 }}>
              {Icons.shield(15)} Consent
            </h4>
            {record.consentConfirmed ? (
              <>
                <p className="small" style={{ margin: '8px 0 0' }}>
                  The speaker agreed to this being recorded and published.
                </p>
                {record.consentNote && (
                  <div className="inset" style={{ marginTop: 10 }}>
                    <p className="tiny dim" style={{ margin: 0 }}>
                      Recorded by {record.recordedByHandle}
                    </p>
                    <p className="small" style={{ margin: '4px 0 0' }}>
                      {record.consentNote}
                    </p>
                  </div>
                )}
              </>
            ) : (
              <p className="small err" style={{ margin: '8px 0 0' }}>
                Consent has not been confirmed, so this account cannot be published.
              </p>
            )}
          </div>

          <div className="panel">
            <h4>About this account</h4>
            <dl className="kv" style={{ marginTop: 10, gridTemplateColumns: '98px minmax(0,1fr)' }}>
              <dt>Spoken in</dt>
              <dd>
                {record.languageName} ({record.nativeName})
              </dd>
              {record.recordedOn && (
                <>
                  <dt>Recorded</dt>
                  <dd>{longDate(record.recordedOn)}</dd>
                </>
              )}
              <dt>Recorded by</dt>
              <dd>
                <Link to={`/people/${record.recordedByHandle}`}>{record.recordedByHandle}</Link>
              </dd>
              <dt>Opened</dt>
              <dd>{record.listenCount} times</dd>
            </dl>
          </div>

          <div className="panel">
            <h4>Why the transcript matters</h4>
            <p className="small muted" style={{ margin: '6px 0 0' }}>
              Audio on its own cannot be searched, translated or quoted. The transcript is what
              makes this findable by someone who has never heard of this person — which is the
              whole point of archiving it.
            </p>
          </div>
        </aside>
      </div>

      {distilling && (
        <DistilModal
          record={record}
          onClose={() => setDistilling(false)}
          onDone={(card) => navigate(`/knowledge/${card.id}`)}
        />
      )}
    </div>
  )
}
