import { useEffect, useMemo, useRef, useState } from 'react'
import { useNavigate, useSearchParams } from 'react-router-dom'
import { api } from '../lib/api'
import { useAuth } from '../lib/auth'
import { useAsync, useDocumentTitle } from '../lib/hooks'
import { EVIDENCE, POST_TYPES, SEASONS, TAG_CATEGORIES } from '../lib/labels'
import VoiceInput, { speechSupported } from '../components/VoiceInput'
import { Chip, Field, Icons, Loading, Notice, SectionHead, SmartImage } from '../components/ui'

const BODY_TEMPLATES = {
  question: `What I am seeing:

Conditions (place, season, water, soil, recent weather):

What I have already checked:

What I want to know before spending money:`,
  field_note: `What I did:

Conditions (place, season, variety, inputs):

What happened:

What I would do differently:`,
  how_to: `Why I did it this way:

Materials and what they cost:

Steps:
1.
2.
3.

Outcome, measured where possible:

What I would tell someone starting:`,
  experiment: `What I compared:

Setup (how many, how long, what was held constant):

What I measured:

What I found:

Honest conclusion and what it cost:`,
  local_practice: `The practice, as it was described to me:

Where and when it is done:

Why it was done, as explained:

What I have observed myself:

What I would want verified:`,
  opportunity: `What is available or needed:

Where (district level):

Dates:

Rate or cost range:

How to reach me (through the platform, please):`,
  research_summary: `What the source says, in plain language:

What it means for a grower here:

What it does not say:

Source:`,
  alert: `What is being reported:

Where, at district level:

What this is based on:

What I suggest others check:`,
}

function MediaUploader({ onUploaded }) {
  const inputRef = useRef(null)
  const [asset, setAsset] = useState(null)
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState(null)

  // Poll until the media worker reports the derivatives are ready.
  useEffect(() => {
    if (!asset || asset.status !== 'processing') return
    let cancelled = false
    const timer = setInterval(async () => {
      try {
        const next = await api.mediaStatus(asset.id)
        if (cancelled) return
        if (next.status !== 'processing') {
          setAsset(next)
          clearInterval(timer)
          if (next.status === 'ready') onUploaded(next)
        }
      } catch {
        clearInterval(timer)
      }
    }, 900)
    return () => {
      cancelled = true
      clearInterval(timer)
    }
  }, [asset, onUploaded])

  async function pick(e) {
    const file = e.target.files?.[0]
    if (!file) return
    setBusy(true)
    setError(null)
    try {
      const created = await api.uploadMedia(file)
      setAsset(created)
    } catch (err) {
      setError(err.message)
    } finally {
      setBusy(false)
    }
  }

  return (
    <div className="stack-sm">
      <input
        ref={inputRef}
        type="file"
        accept="image/jpeg,image/png,video/mp4,video/webm"
        onChange={pick}
        style={{ display: 'none' }}
      />

      <div className="row-wrap">
        <button
          type="button"
          className="btn btn-sm"
          onClick={() => inputRef.current?.click()}
          disabled={busy}
        >
          {Icons.image(14)} {busy ? 'Uploading…' : asset ? 'Replace photo' : 'Add a photo'}
        </button>
        {asset?.status === 'processing' && (
          <span className="tiny dim">Compressing on the worker…</span>
        )}
      </div>

      {error && <span className="err">{error}</span>}

      {asset?.status === 'ready' && (
        <>
          <div className="card" style={{ maxWidth: 320 }}>
            <SmartImage src={asset.thumbUrl} alt="Your upload" ratio="ratio-card" />
          </div>
          <p className="tiny muted" style={{ margin: 0 }}>
            Resized to {asset.width}×{asset.height} and re-encoded —{' '}
            {asset.savingsPercent > 0
              ? `${asset.savingsPercent}% smaller than the original.`
              : 'already well optimised.'}{' '}
            Metadata, including any GPS location, was stripped.
          </p>
        </>
      )}

      {asset?.status === 'failed' && (
        <Notice kind="error">
          That file could not be processed. Try a JPEG or PNG.
        </Notice>
      )}
    </div>
  )
}

export default function NewPost() {
  useDocumentTitle('Contribute')
  const navigate = useNavigate()
  const { profile } = useAuth()
  const [params] = useSearchParams()

  const { data: reference, loading: loadingRef } = useAsync(
    () => Promise.all([api.communities(), api.tags()]).then(([c, t]) => ({ communities: c, tags: t })),
    [],
  )

  const [type, setType] = useState('question')
  const [communitySlug, setCommunitySlug] = useState(params.get('community') || '')
  const [title, setTitle] = useState('')
  const [body, setBody] = useState(BODY_TEMPLATES.question)
  const [evidenceLevel, setEvidenceLevel] = useState('field_experience')
  const [season, setSeason] = useState('')
  const [observedOn, setObservedOn] = useState('')
  const [media, setMedia] = useState(null)
  const [tags, setTags] = useState([])
  const [bodyTouched, setBodyTouched] = useState(false)
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState(null)

  useEffect(() => {
    if (!communitySlug && reference?.communities?.length) {
      setCommunitySlug(params.get('community') || reference.communities[0].slug)
    }
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [reference])

  function chooseType(next) {
    setType(next)
    if (!bodyTouched) setBody(BODY_TEMPLATES[next] || '')
  }

  const tagsByCategory = useMemo(() => {
    const grouped = {}
    ;(reference?.tags || []).forEach((t) => {
      grouped[t.category] = grouped[t.category] || []
      grouped[t.category].push(t)
    })
    return grouped
  }, [reference])

  function toggleTag(slug) {
    setTags((current) =>
      current.includes(slug) ? current.filter((s) => s !== slug) : [...current, slug],
    )
  }

  async function submit(e) {
    e.preventDefault()
    setBusy(true)
    setError(null)
    try {
      const created = await api.createPost({
        communitySlug,
        type,
        title,
        body,
        evidenceLevel,
        season: season || undefined,
        observedOn: observedOn || undefined,
        imageUrl: media?.url || undefined,
        mediaKind: media?.kind || undefined,
        mediaPosterUrl: media?.kind === 'video' ? media.thumbUrl : undefined,
        tags,
      })
      navigate(`/posts/${created.id}`)
    } catch (err) {
      setError(err.message)
      setBusy(false)
    }
  }

  if (loadingRef) {
    return (
      <div className="wrap">
        <Loading />
      </div>
    )
  }

  return (
    <div className="wrap">
      <SectionHead
        as="h1"
        title="Contribute to the commons"
        sub="There is no generic “post something” here. Pick the kind of knowledge you actually have — it decides how the post is structured, searched and, later, distilled."
      />

      <div className="split">
        <form className="stack" onSubmit={submit} style={{ gap: 26 }}>
          {error && <Notice kind="error">{error}</Notice>}

          <Field label="What kind of post is this?">
            <div className="choices">
              {Object.entries(POST_TYPES).map(([key, info]) => (
                <button
                  type="button"
                  key={key}
                  className={`choice${type === key ? ' on' : ''}`}
                  onClick={() => chooseType(key)}
                >
                  <span className="choice-title">{info.label}</span>
                  <span className="choice-desc">{info.desc}</span>
                </button>
              ))}
            </div>
          </Field>

          <div className="grid cols-2" style={{ gap: 16 }}>
            <Field label="Community" htmlFor="n-community">
              <select
                id="n-community"
                className="select"
                value={communitySlug}
                onChange={(e) => setCommunitySlug(e.target.value)}
                required
              >
                {(reference?.communities || []).map((c) => (
                  <option key={c.slug} value={c.slug}>
                    {c.name}
                  </option>
                ))}
              </select>
            </Field>

            <Field
              label="Evidence level"
              hint="Be honest. “Field experience” is respected here."
              htmlFor="n-evidence"
            >
              <select
                id="n-evidence"
                className="select"
                value={evidenceLevel}
                onChange={(e) => setEvidenceLevel(e.target.value)}
              >
                {Object.entries(EVIDENCE).map(([key, info]) => (
                  <option key={key} value={key}>
                    {info.label}
                  </option>
                ))}
              </select>
            </Field>
          </div>

          <Field
            label="Title"
            hint="Specific beats catchy. Include the crop or species and what actually happened."
            htmlFor="n-title"
          >
            <input
              id="n-title"
              className="input"
              value={title}
              onChange={(e) => setTitle(e.target.value)}
              maxLength={240}
              required
              placeholder="Tomato leaves curling upward three weeks after transplant — what should I check first?"
            />
          </Field>

          <Field
            label="The detail"
            hint="The template is a prompt, not a form — replace it with what you have. Markdown works."
            htmlFor="n-body"
          >
            <textarea
              id="n-body"
              className="textarea"
              style={{ minHeight: 320 }}
              value={body}
              onChange={(e) => {
                setBody(e.target.value)
                setBodyTouched(true)
              }}
            />
            <VoiceInput
              language={profile?.primaryLanguage || 'en'}
              label="Dictate instead of typing"
              onText={(text) => {
                setBody((current) => (current ? `${current.trimEnd()} ${text}` : text))
                setBodyTouched(true)
              }}
            />
          </Field>

          <div className="grid cols-2" style={{ gap: 16 }}>
            <Field label="Season" htmlFor="n-season">
              <select
                id="n-season"
                className="select"
                value={season}
                onChange={(e) => setSeason(e.target.value)}
              >
                <option value="">Not season specific</option>
                {Object.entries(SEASONS).map(([key, label]) => (
                  <option key={key} value={key}>
                    {label}
                  </option>
                ))}
              </select>
            </Field>

            <Field
              label="When did this happen?"
              hint="The date of the observation, not of writing."
              htmlFor="n-observed"
            >
              <input
                id="n-observed"
                className="input"
                type="date"
                value={observedOn}
                onChange={(e) => setObservedOn(e.target.value)}
              />
            </Field>
          </div>

          <Field
            label="Photo (optional)"
            hint="Uploads are compressed by a background worker and have their metadata stripped."
          >
            <MediaUploader onUploaded={setMedia} />
          </Field>

          <Field
            label="Tags"
            hint="Pick across axes — domain, crop or species, place, season, method. This is what makes a post findable years later."
          >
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
                        onClick={() => toggleTag(t.slug)}
                      >
                        {t.name}
                      </Chip>
                    ))}
                  </div>
                </div>
              ))}
            </div>
          </Field>

          <div className="row" style={{ gap: 10 }}>
            <button type="submit" className="btn btn-primary" disabled={busy || !title.trim()}>
              {busy ? 'Publishing…' : 'Publish to the commons'}
            </button>
            <button type="button" className="btn btn-quiet" onClick={() => navigate(-1)}>
              Cancel
            </button>
          </div>
        </form>

        <aside className="stack" style={{ gap: 22 }}>
          <div className="panel">
            <h4>{POST_TYPES[type]?.label}</h4>
            <p className="small muted" style={{ margin: '6px 0 0' }}>
              {POST_TYPES[type]?.desc}
            </p>
          </div>

          <div className="panel">
            <h4>What makes a post usable later</h4>
            <ul className="small muted" style={{ margin: '8px 0 0', paddingLeft: '1.1em' }}>
              <li>Say where you are, at district level.</li>
              <li>Say when it happened, and in which season.</li>
              <li>Give the conditions — water, soil, variety, weather.</li>
              <li>Report what you measured, and what you only noticed.</li>
              <li>Say what you would want someone else to verify.</li>
            </ul>
          </div>

          {speechSupported() && (
            <div className="panel">
              <h4 className="row" style={{ gap: 7 }}>
                {Icons.mic(15)} You can speak instead
              </h4>
              <p className="small muted" style={{ margin: '6px 0 0' }}>
                A great deal of what is worth preserving belongs to people who would never type
                several paragraphs. Dictation uses your browser&rsquo;s own engine in your
                language — nothing is sent to us for recognition, and you correct the text
                before posting.
              </p>
            </div>
          )}

          <div className="panel">
            <h4>Privacy</h4>
            <p className="small muted" style={{ margin: '6px 0 0' }}>
              Your district is shown; your exact location is never collected. Photos have their
              EXIF metadata, including GPS coordinates, removed during compression.
            </p>
          </div>

          <div className="panel">
            <h4>Please do not</h4>
            <p className="small muted" style={{ margin: '6px 0 0' }}>
              Promote a product, present one plot&rsquo;s result as a universal recommendation, or
              name a chemical as advice for someone else&rsquo;s field. Describing what you used
              on your own land is fine — prescribing for others is not.
            </p>
          </div>
        </aside>
      </div>
    </div>
  )
}
