import { useEffect, useRef, useState } from 'react'
import { Icons } from './ui'

export function formatDuration(seconds) {
  if (!seconds || seconds < 0) return '--:--'
  const m = Math.floor(seconds / 60)
  const s = Math.floor(seconds % 60)
  return `${m}:${String(s).padStart(2, '0')}`
}

/**
 * A plain audio player, built rather than borrowed so it matches the rest of the
 * interface: hairline borders, no shadow, no hover states.
 *
 * Playback rate is exposed on purpose. Someone transcribing an elder speaking a dialect
 * they only half-know will slow it down, and someone who has heard it before will speed
 * it up — both are the normal way people actually use an archive like this.
 */
export default function AudioPlayer({ src, durationHint = 0, label = 'Recording' }) {
  const audioRef = useRef(null)
  const [playing, setPlaying] = useState(false)
  const [current, setCurrent] = useState(0)
  const [duration, setDuration] = useState(durationHint)
  const [rate, setRate] = useState(1)
  const [failed, setFailed] = useState(false)

  useEffect(() => {
    const audio = audioRef.current
    if (!audio) return undefined

    const onTime = () => setCurrent(audio.currentTime)
    const onMeta = () => {
      if (Number.isFinite(audio.duration)) setDuration(audio.duration)
    }
    const onEnd = () => setPlaying(false)
    const onError = () => setFailed(true)

    audio.addEventListener('timeupdate', onTime)
    audio.addEventListener('loadedmetadata', onMeta)
    audio.addEventListener('ended', onEnd)
    audio.addEventListener('error', onError)
    return () => {
      audio.removeEventListener('timeupdate', onTime)
      audio.removeEventListener('loadedmetadata', onMeta)
      audio.removeEventListener('ended', onEnd)
      audio.removeEventListener('error', onError)
    }
  }, [src])

  if (!src) {
    return (
      <div className="panel">
        <p className="small muted" style={{ margin: 0 }}>
          <span className="strong">Transcript archived; audio not attached.</span> The account
          below was transcribed and translated from a recording that is not part of this build.
          The transcript is the part that stays searchable, translatable and quotable.
        </p>
      </div>
    )
  }

  function toggle() {
    const audio = audioRef.current
    if (!audio) return
    if (playing) {
      audio.pause()
      setPlaying(false)
    } else {
      audio.play().then(() => setPlaying(true)).catch(() => setFailed(true))
    }
  }

  function seek(value) {
    const audio = audioRef.current
    if (!audio) return
    audio.currentTime = value
    setCurrent(value)
  }

  function nudge(by) {
    seek(Math.min(Math.max(0, current + by), duration || current))
  }

  function changeRate(next) {
    setRate(next)
    if (audioRef.current) audioRef.current.playbackRate = next
  }

  return (
    <div className="panel">
      <audio ref={audioRef} src={src} preload="metadata" />

      {failed ? (
        <p className="small err" style={{ margin: 0 }}>
          This recording could not be played. The transcript below is unaffected.
        </p>
      ) : (
        <>
          <div className="row" style={{ gap: 12 }}>
            <button
              type="button"
              className="btn btn-primary"
              onClick={toggle}
              aria-label={playing ? `Pause ${label}` : `Play ${label}`}
              style={{ width: 44, height: 44, padding: 0, borderRadius: '50%', flexShrink: 0 }}
            >
              {playing ? (
                <svg width="15" height="15" viewBox="0 0 24 24" fill="currentColor" aria-hidden="true">
                  <rect x="6" y="5" width="4" height="14" rx="1" />
                  <rect x="14" y="5" width="4" height="14" rx="1" />
                </svg>
              ) : (
                <svg width="15" height="15" viewBox="0 0 24 24" fill="currentColor" aria-hidden="true">
                  <path d="M8 5l12 7-12 7z" />
                </svg>
              )}
            </button>

            <div style={{ flex: 1, minWidth: 0 }}>
              <input
                type="range"
                min={0}
                max={duration || 0}
                step={1}
                value={Math.min(current, duration || 0)}
                onChange={(e) => seek(Number(e.target.value))}
                aria-label="Seek within the recording"
                style={{ width: '100%', accentColor: 'var(--forest)' }}
              />
              <div className="between tiny dim" style={{ marginTop: 2 }}>
                <span className="mono">{formatDuration(current)}</span>
                <span className="mono">{formatDuration(duration)}</span>
              </div>
            </div>
          </div>

          <div className="row-wrap" style={{ gap: 8, marginTop: 12 }}>
            <button type="button" className="btn btn-sm" onClick={() => nudge(-10)}>
              10s back
            </button>
            <button type="button" className="btn btn-sm" onClick={() => nudge(10)}>
              10s forward
            </button>
            <span className="tiny dim" style={{ marginLeft: 6 }}>
              Speed
            </span>
            {[0.75, 1, 1.25, 1.5].map((option) => (
              <button
                key={option}
                type="button"
                className={`btn btn-sm${rate === option ? ' on' : ''}`}
                onClick={() => changeRate(option)}
              >
                {option}&times;
              </button>
            ))}
            <a
              className="btn btn-sm"
              href={src}
              download
              style={{ marginLeft: 'auto' }}
              title="Download the audio"
            >
              {Icons.download(13)} Audio
            </a>
          </div>
        </>
      )}
    </div>
  )
}
