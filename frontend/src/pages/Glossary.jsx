import { useState } from 'react'
import { Link } from 'react-router-dom'
import { api } from '../lib/api'
import { useAuth } from '../lib/auth'
import { useAsync, useDebounced, useDocumentTitle } from '../lib/hooks'
import { GLOSSARY_CATEGORIES, glossaryCategory } from '../lib/labels'
import {
  Chip,
  Empty,
  ErrorState,
  Field,
  Icons,
  Loading,
  Modal,
  Notice,
  SectionHead,
} from '../components/ui'

function AddTermModal({ languages, onClose, onDone }) {
  const [form, setForm] = useState({
    term: '',
    transliteration: '',
    language: 'kn',
    standardName: '',
    scientificName: '',
    category: 'crop',
    region: '',
    notes: '',
  })
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState(null)

  const set = (key) => (e) => setForm((f) => ({ ...f, [key]: e.target.value }))

  async function submit(e) {
    e.preventDefault()
    setBusy(true)
    setError(null)
    try {
      onDone(await api.addTerm(form))
    } catch (err) {
      setError(err.message)
      setBusy(false)
    }
  }

  return (
    <Modal
      title="Record a local term"
      sub="The word as people actually say it where you are, beside the name the rest of the platform uses."
      onClose={onClose}
      footer={
        <>
          <button type="button" className="btn" onClick={onClose} disabled={busy}>
            Cancel
          </button>
          <button type="submit" form="term-form" className="btn btn-primary" disabled={busy}>
            {busy ? 'Saving…' : 'Add term'}
          </button>
        </>
      }
    >
      <form id="term-form" className="stack" onSubmit={submit}>
        {error && <Notice kind="error">{error}</Notice>}

        <div className="grid cols-2" style={{ gap: 14 }}>
          <Field label="Local term" hint="In its own script." htmlFor="g-term">
            <input id="g-term" className="input" value={form.term} onChange={set('term')} required />
          </Field>
          <Field
            label="How it is typed in English"
            hint="So it can be found on any keyboard."
            htmlFor="g-translit"
          >
            <input
              id="g-translit"
              className="input"
              value={form.transliteration}
              onChange={set('transliteration')}
              placeholder="avare"
            />
          </Field>
        </div>

        <div className="grid cols-2" style={{ gap: 14 }}>
          <Field label="Language" htmlFor="g-lang">
            <select id="g-lang" className="select" value={form.language} onChange={set('language')}>
              {languages
                .filter((l) => l.code !== 'en')
                .map((l) => (
                  <option key={l.code} value={l.code}>
                    {l.name} — {l.nativeName}
                  </option>
                ))}
            </select>
          </Field>
          <Field label="Category" htmlFor="g-cat">
            <select id="g-cat" className="select" value={form.category} onChange={set('category')}>
              {Object.entries(GLOSSARY_CATEGORIES).map(([key, label]) => (
                <option key={key} value={key}>
                  {label}
                </option>
              ))}
            </select>
          </Field>
        </div>

        <div className="grid cols-2" style={{ gap: 14 }}>
          <Field label="Standard name" htmlFor="g-std">
            <input
              id="g-std"
              className="input"
              value={form.standardName}
              onChange={set('standardName')}
              placeholder="Field bean"
              required
            />
          </Field>
          <Field label="Scientific name (optional)" htmlFor="g-sci">
            <input
              id="g-sci"
              className="input"
              value={form.scientificName}
              onChange={set('scientificName')}
              placeholder="Lablab purpureus"
            />
          </Field>
        </div>

        <Field
          label="Where this word is used"
          hint="A term can be local to one district. Say which."
          htmlFor="g-region"
        >
          <input
            id="g-region"
            className="input"
            value={form.region}
            onChange={set('region')}
            placeholder="Kolar, Karnataka"
          />
        </Field>

        <Field
          label="Notes"
          hint="What a newcomer would get wrong — a term that covers two different things, or a name that means something else elsewhere."
          htmlFor="g-notes"
        >
          <textarea
            id="g-notes"
            className="textarea"
            style={{ minHeight: 90 }}
            value={form.notes}
            onChange={set('notes')}
          />
        </Field>
      </form>
    </Modal>
  )
}

export default function Glossary() {
  useDocumentTitle('Local terms')
  const { signedIn } = useAuth()

  const [q, setQ] = useState('')
  const [category, setCategory] = useState('')
  const [language, setLanguage] = useState('')
  const [adding, setAdding] = useState(false)
  const debounced = useDebounced(q, 300)

  const { data: languages } = useAsync(() => api.languages(), [])
  const { data, error, loading, reload, setData } = useAsync(
    () => api.glossary({ q: debounced, category, language }),
    [debounced, category, language],
  )

  return (
    <div className="wrap">
      <SectionHead
        as="h1"
        title="Local terms"
        sub="Search only works if the words match. Someone who knows a pest by its village name will never reach a card that calls it something else — so the local word is recorded beside the standard one. These are also the words disappearing fastest."
        action={
          signedIn ? (
            <button type="button" className="btn btn-sm" onClick={() => setAdding(true)}>
              Record a term
            </button>
          ) : (
            <Link to="/signin" className="btn btn-sm">
              Sign in to add
            </Link>
          )
        }
      />

      <div className="card card-pad" style={{ marginBottom: 24 }}>
        <div className="topbar-search" style={{ maxWidth: 'none', marginLeft: 0 }}>
          <span className="search-icon">{Icons.search(16)}</span>
          <input
            className="search-input"
            style={{ fontSize: '0.95rem', padding: '11px 14px 11px 36px' }}
            value={q}
            onChange={(e) => setQ(e.target.value)}
            placeholder="Search in any script, in transliteration, or by the standard name…"
            aria-label="Search local terms"
          />
        </div>

        <div className="stack-sm" style={{ marginTop: 14 }}>
          <div className="row-wrap">
            <span className="tiny dim" style={{ minWidth: 62 }}>
              Category
            </span>
            <Chip as="button" active={category === ''} onClick={() => setCategory('')}>
              All
            </Chip>
            {Object.entries(GLOSSARY_CATEGORIES).map(([key, label]) => (
              <Chip
                key={key}
                as="button"
                active={category === key}
                onClick={() => setCategory(category === key ? '' : key)}
              >
                {label}
              </Chip>
            ))}
          </div>

          <div className="row-wrap">
            <span className="tiny dim" style={{ minWidth: 62 }}>
              Language
            </span>
            <Chip as="button" active={language === ''} onClick={() => setLanguage('')}>
              All
            </Chip>
            {(languages || [])
              .filter((l) => l.code !== 'en')
              .map((l) => (
                <Chip
                  key={l.code}
                  as="button"
                  active={language === l.code}
                  onClick={() => setLanguage(language === l.code ? '' : l.code)}
                >
                  {l.nativeName}
                </Chip>
              ))}
          </div>
        </div>
      </div>

      {loading && <Loading />}
      {error && <ErrorState error={error} onRetry={reload} />}

      {data && data.length === 0 && (
        <Empty title="No terms match that">
          If you know the local word for this, recording it makes everything else on the platform
          findable to the people who use it.
        </Empty>
      )}

      {data && data.length > 0 && (
        <>
          <p className="small muted">
            {data.length} {data.length === 1 ? 'term' : 'terms'}
          </p>
          <div className="grid cols-2">
            {data.map((t, index) => (
              <article
                key={t.id}
                className="card card-pad rise"
                style={{ animationDelay: `${Math.min(index, 10) * 35}ms` }}
              >
                <div className="between" style={{ alignItems: 'flex-start' }}>
                  <div style={{ minWidth: 0 }}>
                    <div
                      className="serif"
                      style={{ fontSize: '1.3rem', color: 'var(--ink)', lineHeight: 1.3 }}
                    >
                      {t.term}
                    </div>
                    {t.transliteration && (
                      <div className="small muted" style={{ fontStyle: 'italic' }}>
                        {t.transliteration}
                      </div>
                    )}
                  </div>
                  <div className="row-wrap" style={{ gap: 6, justifyContent: 'flex-end' }}>
                    <span className="badge">{glossaryCategory(t.category)}</span>
                    <span className="badge">{t.languageName}</span>
                  </div>
                </div>

                <div style={{ marginTop: 12, paddingTop: 12, borderTop: '1px solid var(--line)' }}>
                  <div className="small strong">{t.standardName}</div>
                  {t.scientificName && (
                    <div className="tiny muted" style={{ fontStyle: 'italic' }}>
                      {t.scientificName}
                    </div>
                  )}
                  {t.region && (
                    <div className="tiny dim row" style={{ gap: 5, marginTop: 5 }}>
                      {Icons.pin(12)} {t.region}
                    </div>
                  )}
                </div>

                {t.notes && (
                  <p className="small muted" style={{ margin: '10px 0 0' }}>
                    {t.notes}
                  </p>
                )}

                <div className="between" style={{ marginTop: 12 }}>
                  <span className="tiny dim">
                    {t.contributedByHandle ? `recorded by ${t.contributedByHandle}` : ''}
                  </span>
                  <Link to={`/search?q=${encodeURIComponent(t.standardName)}`} className="tiny">
                    Find knowledge on this →
                  </Link>
                </div>
              </article>
            ))}
          </div>
        </>
      )}

      {adding && (
        <AddTermModal
          languages={languages || []}
          onClose={() => setAdding(false)}
          onDone={(term) => {
            setData((list) => [term, ...(list || [])])
            setAdding(false)
          }}
        />
      )}
    </div>
  )
}
