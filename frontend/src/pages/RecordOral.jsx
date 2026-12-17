import { useEffect, useRef, useState } from 'react'
import { useNavigate } from 'react-router-dom'
import { api } from '../lib/api'
import { useAuth } from '../lib/auth'
import { useAsync, useDocumentTitle } from '../lib/hooks'
import { TAG_CATEGORIES } from '../lib/labels'
import AudioPlayer, { formatDuration } from '../components/AudioPlayer'
import VoiceInput, { speechSupported } from '../components/VoiceInput'
import { Chip, Field, Icons, Loading, Notice, SectionHead } from '../components/ui'

/**
 * Records straight from the browser. This is the point of the whole feature: a grandchild
 * with a phone can capture an elder in the field without any equipment, any app install, or
 * anyone needing to type while the person is still talking.
 */
function Recorder({ onUploaded }) {
  const [state, setState] = useState('idle') // idle | recording | recorded | uploading | done
  const [elapsed, setElapsed] = useState(0)
  const [previewUrl, setPreviewUrl] = useState(null)
  const [asset, setAsset] = useState(null)
  const [error, setError] = useState(null)

  const recorderRef = useRef(null)
  const chunksRef = useRef([])
  const streamRef = useRef(null)
  const timerRef = useRef(null)
  const fileRef = useRef(null)

  const supported =
    typeof window !== 'undefined' &&
    typeof window.MediaRecorder !== 'undefined' &&
    navigator.mediaDevices?.getUserMedia

  useEffect(
    () => () => {
      clearInterval(timerRef.current)
      streamRef.current?.getTracks().forEach((t) => t.stop())
      if (previewUrl) URL.revokeObjectURL(previewUrl)
    },
    [previewUrl],
  )

  async function start() {
    setError(null)
    try {
      const stream = await navigator.mediaDevices.getUserMedia({ audio: true })
      streamRef.current = stream
      chunksRef.current = []

      const recorder = new MediaRecorder(stream)
      recorder.ondataavailable = (e) => {
        if (e.data.size > 0) chunksRef.current.push(e.data)
      }
      recorder.onstop = () => {
        const blob = new Blob(chunksRef.current, { type: recorder.mimeType || 'audio/webm' })
        setPreviewUrl(URL.createObjectURL(blob))
        chunksRef.current = [blob]
        setState('recorded')
        streamRef.current?.getTracks().forEach((t) => t.stop())
      }

      recorder.start()
      recorderRef.current = recorder
      setElapsed(0)
      setState('recording')
      timerRef.current = setInterval(() => setElapsed((n) => n + 1), 1000)
    } catch {
      setError(
        'Microphone access was refused. Allow it in your browser, or upload an audio file instead.',
      )
    }
  }

  function stop() {
    clearInterval(timerRef.current)
    recorderRef.current?.stop()
  }

  async function upload(blobOrFile) {
    setState('uploading')
    setError(null)
    try {
      const file =
        blobOrFile instanceof File
          ? blobOrFile
          : new File([blobOrFile], 'account.webm', { type: blobOrFile.type || 'audio/webm' })

      let created = await api.uploadMedia(file, 'audio')
      for (let i = 0; i < 40 && created.status === 'processing'; i += 1) {
        await new Promise((r) => setTimeout(r, 700))
        created = await api.mediaStatus(created.id)
      }
      if (created.status === 'failed') throw new Error('That recording could not be processed.')
      setAsset(created)
      setState('done')
      onUploaded(created)
    } catch (err) {
      setError(err.message)
      setState('recorded')
    }
  }

  return (
    <div className="stack-sm">
      <input
        ref={fileRef}
        type="file"
        accept="audio/*"
        style={{ display: 'none' }}
        onChange={(e) => {
          const file = e.target.files?.[0]
          if (file) {
            setPreviewUrl(URL.createObjectURL(file))
            upload(file)
          }
        }}
      />

      {error && <Notice kind="error">{error}</Notice>}

      {state === 'idle' && (
        <div className="row-wrap" style={{ gap: 8 }}>
          {supported && (
            <button type="button" className="btn btn-primary" onClick={start}>
              {Icons.mic(15)} Start recording
            </button>
          )}
          <button type="button" className="btn" onClick={() => fileRef.current?.click()}>
            Upload an audio file
          </button>
        </div>
      )}

      {state === 'recording' && (
        <div className="row-wrap" style={{ gap: 12 }}>
          <button type="button" className="btn btn-danger" onClick={stop}>
            Stop recording
          </button>
          <span className="small row" style={{ gap: 7 }}>
            <span
              style={{
                width: 9,
                height: 9,
                borderRadius: '50%',
                background: '#a8503a',
                display: 'inline-block',
              }}
              aria-hidden="true"
            />
            Recording — <span className="mono">{formatDuration(elapsed)}</span>
          </span>
        </div>
      )}

      {(state === 'recorded' || state === 'uploading' || state === 'done') && previewUrl && (
        <>
          <AudioPlayer src={previewUrl} durationHint={elapsed} label="your recording" />
          <div className="row-wrap" style={{ gap: 8 }}>
            {state === 'recorded' && (
              <button
                type="button"
                className="btn btn-primary btn-sm"
                onClick={() => upload(chunksRef.current[0])}
              >
                Use this recording
              </button>
            )}
            {state === 'uploading' && (
              <span className="small muted">Uploading and compressing…</span>
            )}
            {state === 'done' && asset && (
              <span className="small" style={{ color: 'var(--forest)' }}>
                {Icons.check(14)} Attached
                {asset.durationSeconds
                  ? ` · ${formatDuration(asset.durationSeconds)}`
                  : ''}
                {asset.savingsPercent > 0 ? ` · ${asset.savingsPercent}% smaller` : ''}
              </span>
            )}
            {state !== 'uploading' && (
              <button
                type="button"
                className="btn btn-sm"
                onClick={() => {
                  setState('idle')
                  setAsset(null)
                  setPreviewUrl(null)
                  onUploaded(null)
                }}
              >
                Start over
              </button>
            )}
          </div>
        </>
      )}

      {!supported && state === 'idle' && (
        <p className="tiny muted" style={{ margin: 0 }}>
          This browser cannot record directly. Record on your phone and upload the file.
        </p>
      )}
    </div>
  )
}

export default function RecordOral() {
  useDocumentTitle('Record an account')
  const navigate = useNavigate()
  const { profile } = useAuth()

  const { data: reference, loading } = useAsync(
    () => Promise.all([api.languages(), api.tags()]).then(([languages, tags]) => ({ languages, tags })),
    [],
  )

  const [form, setForm] = useState({
    title: '',
    summary: '',
    speakerName: '',
    speakerRole: '',
    speakerContext: '',
    state: '',
    district: '',
    language: 'kn',
    transcript: '',
    translationLanguage: 'en',
    translation: '',
    recordedOn: new Date().toISOString().slice(0, 10),
    consentNote: '',
  })
  const [consent, setConsent] = useState(false)
  const [audioMediaId, setAudioMediaId] = useState(null)
  const [tags, setTags] = useState([])
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState(null)

  const set = (key) => (e) => setForm((f) => ({ ...f, [key]: e.target.value }))

  const tagsByCategory = {}
  ;(reference?.tags || []).forEach((t) => {
    tagsByCategory[t.category] = tagsByCategory[t.category] || []
    tagsByCategory[t.category].push(t)
  })

  async function submit(status) {
    setBusy(true)
    setError(null)
    try {
      const created = await api.createOralRecord({
        ...form,
        audioMediaId,
        consentConfirmed: consent,
        tags,
        status,
      })
      navigate(`/oral/${created.id}`)
    } catch (err) {
      setError(err.message)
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

  const canPublish = consent && form.transcript.trim() && form.title.trim() && form.speakerName.trim()

  return (
    <div className="wrap">
      <SectionHead
        as="h1"
        title="Record an account"
        sub="For knowledge held by someone who will not write it down themselves. You are the recorder; they remain the author of what they know."
      />

      <div className="split">
        <form className="stack" style={{ gap: 28 }} onSubmit={(e) => e.preventDefault()}>
          {error && <Notice kind="error">{error}</Notice>}

          <section className="stack">
            <h2 style={{ fontSize: '1.2rem' }}>1. The recording</h2>
            <Recorder onUploaded={(asset) => setAudioMediaId(asset ? asset.id : null)} />
          </section>

          <section className="stack">
            <h2 style={{ fontSize: '1.2rem' }}>2. Who is speaking</h2>

            <div className="grid cols-2" style={{ gap: 14 }}>
              <Field label="Their name" htmlFor="o-name">
                <input
                  id="o-name"
                  className="input"
                  value={form.speakerName}
                  onChange={set('speakerName')}
                  placeholder="Venkataramana Gowda"
                  required
                />
              </Field>
              <Field label="What they do, and age if they are happy to say" htmlFor="o-role">
                <input
                  id="o-role"
                  className="input"
                  value={form.speakerRole}
                  onChange={set('speakerRole')}
                  placeholder="Farmer, 78"
                />
              </Field>
            </div>

            <Field
              label="Why their word carries weight"
              hint="Not a credential — a reason to listen. How long, and on what land or water."
              htmlFor="o-context"
            >
              <textarea
                id="o-context"
                className="textarea"
                style={{ minHeight: 80 }}
                value={form.speakerContext}
                onChange={set('speakerContext')}
                placeholder="Has sown ragi on the same land near Vemagal since 1968."
              />
            </Field>

            <div className="grid cols-3" style={{ gap: 14 }}>
              <Field label="State" htmlFor="o-state">
                <input id="o-state" className="input" value={form.state} onChange={set('state')} />
              </Field>
              <Field label="District" hint="District only." htmlFor="o-district">
                <input
                  id="o-district"
                  className="input"
                  value={form.district}
                  onChange={set('district')}
                />
              </Field>
              <Field label="Language spoken" htmlFor="o-lang">
                <select
                  id="o-lang"
                  className="select"
                  value={form.language}
                  onChange={set('language')}
                >
                  {(reference?.languages || []).map((l) => (
                    <option key={l.code} value={l.code}>
                      {l.name} — {l.nativeName}
                    </option>
                  ))}
                </select>
              </Field>
            </div>
          </section>

          <section className="stack">
            <h2 style={{ fontSize: '1.2rem' }}>3. What was said</h2>

            <div className="grid cols-2" style={{ gap: 14 }}>
              <Field label="Title for the account" htmlFor="o-title">
                <input
                  id="o-title"
                  className="input"
                  value={form.title}
                  onChange={set('title')}
                  placeholder="Reading the pre-monsoon sky before sowing ragi"
                  required
                />
              </Field>
              <Field label="When was this recorded?" htmlFor="o-date">
                <input
                  id="o-date"
                  className="input"
                  type="date"
                  value={form.recordedOn}
                  onChange={set('recordedOn')}
                />
              </Field>
            </div>

            <Field
              label="One-paragraph summary"
              hint="In English, so the archive can be browsed by people who do not read the language."
              htmlFor="o-summary"
            >
              <textarea
                id="o-summary"
                className="textarea"
                style={{ minHeight: 90 }}
                value={form.summary}
                onChange={set('summary')}
              />
            </Field>

            <Field
              label="Transcript, in the language spoken"
              hint="Required before publishing. Audio alone cannot be searched, translated or quoted, so it would not be findable later."
              htmlFor="o-transcript"
            >
              <textarea
                id="o-transcript"
                className="textarea"
                style={{ minHeight: 220 }}
                value={form.transcript}
                onChange={set('transcript')}
              />
              {speechSupported() && (
                <VoiceInput
                  language={form.language}
                  label="Dictate the transcript"
                  onText={(text) =>
                    setForm((f) => ({
                      ...f,
                      transcript: f.transcript ? `${f.transcript.trimEnd()} ${text}` : text,
                    }))
                  }
                />
              )}
            </Field>

            <Field
              label="Translation (optional, but it is what lets this travel)"
              htmlFor="o-translation"
            >
              <textarea
                id="o-translation"
                className="textarea"
                style={{ minHeight: 160 }}
                value={form.translation}
                onChange={set('translation')}
              />
            </Field>
          </section>

          <section className="stack">
            <h2 style={{ fontSize: '1.2rem' }}>4. Consent</h2>

            <Notice kind="warn">
              Recording someone and publishing them is something done <em>to</em> a person. Before
              you publish, they need to know it will be public, under their name, and that they
              can have it taken down.
            </Notice>

            <label
              className="row"
              style={{ gap: 10, alignItems: 'flex-start', cursor: 'pointer' }}
            >
              <input
                type="checkbox"
                checked={consent}
                onChange={(e) => setConsent(e.target.checked)}
                style={{ marginTop: 3, width: 17, height: 17, accentColor: 'var(--forest)' }}
              />
              <span className="small">
                I asked this person, and they agreed to being recorded and to this being published
                publicly with their name. They understand they can ask for it to be removed.
              </span>
            </label>

            <Field
              label="What did you tell them?"
              hint="Recorded on the account and shown publicly, so a reader can judge how the consent was obtained."
              htmlFor="o-consent"
            >
              <textarea
                id="o-consent"
                className="textarea"
                style={{ minHeight: 90 }}
                value={form.consentNote}
                onChange={set('consentNote')}
                placeholder="I explained that this would go on a public website, that their name would be shown, and that they could ask me to remove it at any time."
              />
            </Field>
          </section>

          <section className="stack">
            <h2 style={{ fontSize: '1.2rem' }}>5. Tags</h2>
            <div className="stack-sm">
              {Object.entries(tagsByCategory).map(([category, list]) => (
                <div key={category}>
                  <span className="tiny dim" style={{ display: 'block', marginBottom: 5 }}>
                    {TAG_CATEGORIES[category] || category}
                  </span>
                  <div className="row-wrap">
                    {list.map((t) => (
                      <Chip
                        key={t.slug}
                        as="button"
                        active={tags.includes(t.slug)}
                        onClick={() =>
                          setTags((cur) =>
                            cur.includes(t.slug)
                              ? cur.filter((x) => x !== t.slug)
                              : [...cur, t.slug],
                          )
                        }
                      >
                        {t.name}
                      </Chip>
                    ))}
                  </div>
                </div>
              ))}
            </div>
          </section>

          <div className="row-wrap" style={{ gap: 10 }}>
            <button
              type="button"
              className="btn btn-primary"
              disabled={busy || !canPublish}
              onClick={() => submit('published')}
            >
              {busy ? 'Saving…' : 'Publish to the archive'}
            </button>
            <button
              type="button"
              className="btn"
              disabled={busy || !form.title.trim() || !form.speakerName.trim()}
              onClick={() => submit('draft')}
            >
              Save as draft
            </button>
            <button type="button" className="btn btn-quiet" onClick={() => navigate(-1)}>
              Cancel
            </button>
          </div>

          {!canPublish && (
            <p className="tiny muted" style={{ margin: 0 }}>
              Publishing needs a title, the speaker&rsquo;s name, a transcript, and confirmed
              consent. You can save a draft now and finish the transcript later.
            </p>
          )}
        </form>

        <aside className="stack" style={{ gap: 22 }}>
          <div className="panel">
            <h4>How to ask</h4>
            <ul className="small muted" style={{ margin: '8px 0 0', paddingLeft: '1.1em' }}>
              <li>Ask about one thing, not their whole life. A single practice goes deeper.</li>
              <li>Ask what they have <em>stopped</em> trusting. That answer is usually the valuable one.</li>
              <li>Let silences run. People finish their own thoughts if you wait.</li>
              <li>Ask them to say the local names for things, and record those too.</li>
            </ul>
          </div>

          <div className="panel">
            <h4>You are not the author</h4>
            <p className="small muted" style={{ margin: '6px 0 0' }}>
              The speaker is credited as the holder of the knowledge. You are credited for the
              recording. If this is later distilled into a knowledge card, the citation names
              them, not you.
            </p>
          </div>

          <div className="panel">
            <h4>Privacy</h4>
            <p className="small muted" style={{ margin: '6px 0 0' }}>
              District level only, as everywhere else. If the speaker would rather not be named,
              put a pseudonym in the name field and say so in the consent note —
              {profile ? ` you (${profile.handle})` : ' you'} remain accountable for the
              recording either way.
            </p>
          </div>
        </aside>
      </div>
    </div>
  )
}
