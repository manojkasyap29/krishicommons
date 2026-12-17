import { useState } from 'react'
import { Link } from 'react-router-dom'
import { api } from '../lib/api'
import { useAuth } from '../lib/auth'
import { useAsync, useDebounced, useDocumentTitle } from '../lib/hooks'
import { longDate } from '../lib/labels'
import { formatDuration } from '../components/AudioPlayer'
import { Chip, Empty, ErrorState, Icons, Loading, SectionHead } from '../components/ui'

export default function OralArchive() {
  useDocumentTitle('Oral archive')
  const { signedIn } = useAuth()

  const [q, setQ] = useState('')
  const [language, setLanguage] = useState('')
  const debounced = useDebounced(q, 300)

  const { data: languages } = useAsync(() => api.languages(), [])
  const { data, error, loading, reload } = useAsync(
    () => api.oralRecords({ q: debounced, language, status: 'published' }),
    [debounced, language],
  )

  return (
    <div className="wrap">
      <SectionHead
        as="h1"
        title="Oral archive"
        sub="The deepest knowledge here belongs to people who will never type a post. It is not being lost because it is wrong — it is being lost because nobody wrote it down in time. Each account is recorded with the speaker's consent, transcribed in the language spoken, and translated so it can travel."
        action={
          signedIn ? (
            <Link to="/oral/new" className="btn btn-primary btn-sm">
              {Icons.mic(14)} Record an account
            </Link>
          ) : (
            <Link to="/signin" className="btn btn-sm">
              Sign in to record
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
            placeholder="Search the transcripts, translations or speakers…"
            aria-label="Search the oral archive"
          />
        </div>
        <div className="row-wrap" style={{ marginTop: 14 }}>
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

      {loading && <Loading />}
      {error && <ErrorState error={error} onRetry={reload} />}

      {data && data.length === 0 && (
        <Empty
          title="No accounts match that"
          action={
            signedIn ? (
              <Link to="/oral/new" className="btn btn-primary btn-sm">
                Record one
              </Link>
            ) : null
          }
        >
          If someone near you holds knowledge nobody has written down, this is the place for it.
        </Empty>
      )}

      {data && data.length > 0 && (
        <div className="stack" style={{ gap: 0 }}>
          <p className="small muted">
            {data.length} {data.length === 1 ? 'account' : 'accounts'}
          </p>
          <div className="card card-pad">
            {data.map((record, index) => (
              <article
                key={record.id}
                className="post-row rise"
                style={{
                  animationDelay: `${Math.min(index, 8) * 45}ms`,
                  gridTemplateColumns: 'minmax(0, 1fr) 190px',
                }}
              >
                <div>
                  <div className="row-wrap">
                    <span className="badge">
                      {Icons.mic(11)} Oral account
                    </span>
                    <span className="badge">{record.nativeName}</span>
                    {record.translation && <span className="badge">Translated</span>}
                    {record.knowledgeCardId && (
                      <Link
                        to={`/knowledge/${record.knowledgeCardId}`}
                        className="badge status-published"
                      >
                        {Icons.book(11)} In the knowledge base
                      </Link>
                    )}
                  </div>

                  <Link to={`/oral/${record.id}`} className="post-row-title">
                    {record.title}
                  </Link>

                  <p className="small muted clamp-2" style={{ marginBottom: 10 }}>
                    {record.summary}
                  </p>

                  <div className="meta">
                    <span className="strong" style={{ fontSize: '0.78rem' }}>
                      {record.speakerName}
                    </span>
                    {record.speakerRole && (
                      <>
                        <span className="meta-sep">·</span>
                        <span>{record.speakerRole}</span>
                      </>
                    )}
                    <span className="meta-sep">·</span>
                    <span>{[record.district, record.state].filter(Boolean).join(', ')}</span>
                    {record.recordedOn && (
                      <>
                        <span className="meta-sep">·</span>
                        <span>recorded {longDate(record.recordedOn)}</span>
                      </>
                    )}
                  </div>

                  {record.tags?.length > 0 && (
                    <div className="row-wrap" style={{ marginTop: 10 }}>
                      {record.tags.slice(0, 5).map((tag) => (
                        <Chip key={tag.slug} to={`/explore?tag=${tag.slug}`}>
                          {tag.name}
                        </Chip>
                      ))}
                    </div>
                  )}
                </div>

                <div className="stack-sm" style={{ alignItems: 'flex-end' }}>
                  <Link to={`/oral/${record.id}`} className="btn btn-sm">
                    {record.audioUrl ? 'Listen and read' : 'Read the account'}
                  </Link>
                  <span className="tiny dim">
                    {record.durationSeconds
                      ? formatDuration(record.durationSeconds)
                      : 'transcript'}
                    {' · '}
                    {record.listenCount} opened
                  </span>
                </div>
              </article>
            ))}
          </div>
        </div>
      )}

      <div className="panel" style={{ marginTop: 32 }}>
        <h4 className="row" style={{ gap: 7 }}>
          {Icons.shield(15)} How consent works here
        </h4>
        <p className="small muted" style={{ margin: '8px 0 0' }}>
          Recording someone and publishing them is something done <em>to</em> a person. Every
          account stores who confirmed the speaker agreed and what they were told, and no account
          can be published without it. The speaker is credited as the holder of the knowledge;
          whoever did the recording is credited only for the recording.
        </p>
      </div>
    </div>
  )
}
