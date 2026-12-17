import { useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import { api } from '../lib/api'
import { useAuth } from '../lib/auth'
import { useDocumentTitle } from '../lib/hooks'
import { EvidenceBadge, Field, Loading, Notice, SectionHead } from '../components/ui'

/**
 * Ask a question and get an answer built only from sources that apply where you are.
 *
 * The important thing on this page is not the answer — it is the line above it saying
 * what the system assumed about your crop, zone and season. An answer whose
 * assumptions are hidden cannot be corrected by the only person who can tell it is
 * wrong, which is the farmer reading it.
 */

const ORIGIN_LABELS = {
  knowledge_card: 'Knowledge card',
  kcc_answer: 'Kisan Call Centre',
  oral_account: 'Recorded account',
  advisory: 'Official advisory',
  practice_guide: 'Package of practice',
}

function AssumptionBar({ context, explanation }) {
  const stated = Object.entries(context || {}).filter(([, value]) => value)
  return (
    <div className="panel" style={{ padding: '12px 14px', marginBottom: 18 }}>
      <p className="small" style={{ margin: 0 }}>
        {stated.length > 0 ? (
          <>
            <strong>Answered for:</strong>{' '}
            {stated.map(([key, value]) => (
              <span key={key} className="chip" style={{ marginRight: 6 }}>
                {key.replace('_id', '').replace('_', ' ')}: {value}
              </span>
            ))}
          </>
        ) : (
          <>
            <strong>No crop or district given</strong> — this is general guidance, not
            advice for your conditions. Add them below for a filtered answer.
          </>
        )}
      </p>
      {explanation && (
        <p className="small muted" style={{ margin: '6px 0 0' }}>
          {explanation}
        </p>
      )}
    </div>
  )
}

function SourceCard({ source, index }) {
  const href =
    source.origin_type === 'knowledge_card'
      ? `/knowledge/${source.origin_id}`
      : source.origin_type === 'oral_account'
        ? `/oral/${source.origin_id}`
        : null

  return (
    <article className="panel" style={{ padding: 14 }}>
      <div className="row between" style={{ gap: 10, alignItems: 'flex-start' }}>
        <div style={{ minWidth: 0 }}>
          <p className="small muted" style={{ margin: 0 }}>
            [{index}] {ORIGIN_LABELS[source.origin_type] || source.origin_type}
            {source.source_name ? ` · ${source.source_name}` : ''}
          </p>
          <h4 style={{ margin: '4px 0 0', fontSize: '1rem' }}>
            {href ? <Link to={href}>{source.title}</Link> : source.title}
          </h4>
        </div>
        <EvidenceBadge level={source.evidence_level} />
      </div>
      {source.content && (
        <p className="small" style={{ margin: '10px 0 0', whiteSpace: 'pre-wrap' }}>
          {source.content.length > 420
            ? `${source.content.slice(0, 420).trimEnd()}…`
            : source.content}
        </p>
      )}
    </article>
  )
}

export default function Ask() {
  useDocumentTitle('Ask')
  const { profile } = useAuth()

  const [question, setQuestion] = useState('')
  const [crop, setCrop] = useState('')
  const [state, setState] = useState('')
  const [district, setDistrict] = useState('')
  const [sownOn, setSownOn] = useState('')
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState(null)
  const [result, setResult] = useState(null)
  const [health, setHealth] = useState(null)

  useEffect(() => {
    api.askHealth().then(setHealth).catch(() => setHealth({ status: 'unreachable' }))
  }, [])

  useEffect(() => {
    if (profile?.state && !state) setState(profile.state)
    if (profile?.district && !district) setDistrict(profile.district)
    // Only on profile arrival: typing over a prefilled value must stick.
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [profile])

  async function submit(event) {
    event.preventDefault()
    if (!question.trim()) return
    setBusy(true)
    setError(null)
    try {
      setResult(
        await api.ask({
          question: question.trim(),
          crop: crop.trim() || null,
          state: state.trim() || null,
          district: district.trim() || null,
          sownOn: sownOn || null,
        }),
      )
    } catch (err) {
      setError(err)
    } finally {
      setBusy(false)
    }
  }

  const degraded = health && health.status !== 'ok' && health.status !== 'disabled'

  return (
    <div className="stack" style={{ gap: 22 }}>
      <SectionHead
        title="Ask"
        sub="Your question is answered only from sources recorded as applying to your crop and your agro-climatic zone. Every claim names the source it came from, with its evidence label attached."
        as="h1"
      />

      {degraded && (
        <Notice kind="error">
          The answering service is {health.status}.{' '}
          {health.detail || 'Start it with: uvicorn ai_service.main:app --port 8100'}
        </Notice>
      )}

      <form className="panel stack" style={{ gap: 14, padding: 16 }} onSubmit={submit}>
        <Field label="Your question" htmlFor="ask-question">
          <textarea
            id="ask-question"
            rows={3}
            value={question}
            onChange={(e) => setQuestion(e.target.value)}
            placeholder="e.g. My ragi leaves are turning yellow at the bottom, what should I apply?"
          />
        </Field>

        <div className="row" style={{ gap: 12, flexWrap: 'wrap' }}>
          <Field label="Crop" hint="Local name is fine — avare, ragi, thakkali" htmlFor="ask-crop">
            <input
              id="ask-crop"
              value={crop}
              onChange={(e) => setCrop(e.target.value)}
              placeholder="Ragi"
            />
          </Field>
          <Field label="State" htmlFor="ask-state">
            <input id="ask-state" value={state} onChange={(e) => setState(e.target.value)} />
          </Field>
          <Field label="District" htmlFor="ask-district">
            <input
              id="ask-district"
              value={district}
              onChange={(e) => setDistrict(e.target.value)}
            />
          </Field>
          <Field
            label="Sowing date"
            hint="Decides the crop stage — more useful than today's date"
            htmlFor="ask-sown"
          >
            <input
              id="ask-sown"
              type="date"
              value={sownOn}
              onChange={(e) => setSownOn(e.target.value)}
            />
          </Field>
        </div>

        <div className="row between">
          <p className="small muted" style={{ margin: 0, maxWidth: 520 }}>
            Community knowledge, not official advice. For a spreading pest, a sick
            animal, or chemicals near harvest, contact your KVK or agriculture officer.
          </p>
          <button type="submit" className="btn btn-primary" disabled={busy || !question.trim()}>
            {busy ? 'Looking…' : 'Ask'}
          </button>
        </div>
      </form>

      {busy && <Loading label="Searching sources for your region" />}
      {error && <Notice kind="error">{error.message}</Notice>}

      {result && !busy && (
        <div className="stack" style={{ gap: 18 }}>
          <AssumptionBar
            context={result.assumed_context}
            explanation={result.context_explanation}
          />

          {result.answer && (
            <div className="panel" style={{ padding: 16 }}>
              <h3 style={{ marginTop: 0, fontSize: '1.05rem' }}>Answer</h3>
              <p style={{ whiteSpace: 'pre-wrap', margin: 0 }}>{result.answer}</p>
              {result.note && (
                <p className="small muted" style={{ marginBottom: 0 }}>{result.note}</p>
              )}
            </div>
          )}

          <div className="stack" style={{ gap: 12 }}>
            <SectionHead
              title={`Sources (${result.hits?.length || 0})`}
              sub="In the order the system ranked them. Nothing outside this list was used."
            />
            {(result.hits || []).map((hit, index) => (
              <SourceCard key={hit.chunk_id} source={hit} index={index + 1} />
            ))}
            {(result.hits || []).length === 0 && (
              <Notice kind="info">
                Nothing in the knowledge base applies to your crop and region yet. That
                is recorded as a gap — <Link to="/gaps">see the gaps board</Link>.
              </Notice>
            )}
          </div>

          <p className="small muted">
            Retrieved in {result.retrieval_ms} ms, answered in {result.total_ms} ms.
          </p>
        </div>
      )}
    </div>
  )
}
