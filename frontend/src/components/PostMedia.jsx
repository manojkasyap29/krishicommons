import { useEffect, useRef, useState } from 'react'
import { Icons } from './ui'

/**
 * Post media.
 *
 * Three things this has to get right, in order of how much they matter:
 *
 * 1. **The feed must not move.** The box is sized from the image's real dimensions
 *    before anything downloads, so a photograph arriving never pushes the rest of the
 *    page down. On a phone that shift is what makes you tap the wrong thing.
 *
 * 2. **Something must appear immediately.** The 480px thumbnail the media worker
 *    already writes loads in a few kilobytes and sits under the full image, blurred,
 *    until it arrives. On a village connection that is the difference between a blank
 *    rectangle and a recognisable photograph.
 *
 * 3. **Images are contained, never cropped.** Here a photo is usually evidence — a
 *    curled leaf, a discoloured gill, a crack in the soil — and a square crop can
 *    remove the very thing the post is asking about. So the *box* is clamped to a sane
 *    range of shapes and the *image* is fitted inside it. Nothing is ever cut off.
 *
 * Video follows the feed convention people already expect: it plays muted when it is
 * on screen and stops the moment it leaves. Without that last part, scrolling past
 * five videos leaves five videos playing.
 */

// The range of shapes the box is allowed to take, borrowed from the familiar feeds:
// nothing narrower than 4:5 and nothing wider than 1.91:1. A photograph outside that
// range is letterboxed inside the clamped box rather than cropped to fit it.
const MIN_RATIO = 0.8
const MAX_RATIO = 1.91
// Used when the server does not know the dimensions — older rows, or an image from
// somewhere the media worker never measured.
const FALLBACK_RATIO = 1.5

function aspectRatio(post) {
  const width = Number(post.imageWidth) || 0
  const height = Number(post.imageHeight) || 0
  if (width <= 0 || height <= 0) return FALLBACK_RATIO
  return Math.min(MAX_RATIO, Math.max(MIN_RATIO, width / height))
}

/* ---------------------------------------------------------------- image ---- */

function PostImage({ post, size, onFailed }) {
  const [loaded, setLoaded] = useState(false)
  const [blurFailed, setBlurFailed] = useState(false)
  const imgRef = useRef(null)

  // An image already in the browser cache fires its load event before React attaches
  // the handler, which would otherwise leave the blur showing over a loaded photo.
  useEffect(() => {
    if (imgRef.current?.complete) setLoaded(true)
  }, [post.imageUrl])

  return (
    <>
      {post.thumbUrl && !blurFailed && (
        <img
          className={`media-blur${loaded ? ' gone' : ''}`}
          src={post.thumbUrl}
          alt=""
          aria-hidden="true"
          draggable="false"
          // Silently. The blur is decoration — if it does not arrive the photograph
          // still does, and hiding the photograph because its placeholder failed
          // would be the worst possible trade.
          onError={() => setBlurFailed(true)}
        />
      )}
      <img
        ref={imgRef}
        className={`media-el${loaded ? ' loaded' : ''}`}
        src={post.imageUrl}
        alt={post.title}
        width={post.imageWidth || undefined}
        height={post.imageHeight || undefined}
        loading={size === 'detail' ? 'eager' : 'lazy'}
        decoding="async"
        draggable="false"
        onLoad={() => setLoaded(true)}
        onError={onFailed}
      />
    </>
  )
}

/* ---------------------------------------------------------------- video ---- */

function PostVideo({ post, size, onFailed }) {
  const videoRef = useRef(null)
  const [muted, setMuted] = useState(true)
  const [playing, setPlaying] = useState(false)

  useEffect(() => {
    const video = videoRef.current
    if (!video) return undefined

    // Respect a reduced-motion preference: autoplaying video is motion.
    const reduced = window.matchMedia?.('(prefers-reduced-motion: reduce)')?.matches
    if (reduced) return undefined

    const observer = new IntersectionObserver(
      ([entry]) => {
        if (entry.isIntersecting && entry.intersectionRatio >= 0.6) {
          // play() rejects if the browser declines autoplay; that is not an error
          // worth surfacing, the controls are right there.
          video.play().then(() => setPlaying(true)).catch(() => {})
        } else {
          video.pause()
          setPlaying(false)
        }
      },
      { threshold: [0, 0.6, 1] },
    )

    observer.observe(video)
    return () => {
      observer.disconnect()
      video.pause()
    }
  }, [post.imageUrl])

  // Pause when the tab goes away, so audio never plays to an empty room.
  useEffect(() => {
    function onVisibility() {
      if (document.hidden) videoRef.current?.pause()
    }
    document.addEventListener('visibilitychange', onVisibility)
    return () => document.removeEventListener('visibilitychange', onVisibility)
  }, [])

  function toggleMute(event) {
    // The whole card is a link to the post; the sound button must not follow it.
    event.preventDefault()
    event.stopPropagation()
    const video = videoRef.current
    if (!video) return
    video.muted = !video.muted
    setMuted(video.muted)
  }

  return (
    <>
      <video
        ref={videoRef}
        className="media-el loaded"
        src={post.imageUrl}
        poster={post.mediaPosterUrl || post.thumbUrl || undefined}
        controls={size === 'detail'}
        muted
        loop
        playsInline
        preload="metadata"
        onError={onFailed}
      />
      <span className="media-tag">Video</span>
      <button
        type="button"
        className="media-sound"
        onClick={toggleMute}
        aria-label={muted ? 'Unmute video' : 'Mute video'}
        title={muted ? 'Unmute' : 'Mute'}
      >
        {muted ? Icons.soundOff(15) : Icons.soundOn(15)}
      </button>
      {!playing && size !== 'detail' && (
        <span className="media-play" aria-hidden="true">
          {Icons.play(18)}
        </span>
      )}
    </>
  )
}

/* --------------------------------------------------------------- export ---- */

export default function PostMedia({ post, size = 'feed' }) {
  const [failed, setFailed] = useState(false)
  if (!post.imageUrl || failed) return null

  const isVideo = post.mediaKind === 'video'

  return (
    <div
      className={`post-media${size === 'detail' ? ' post-media-lg' : ''}`}
      /*
       * The one property that stops the feed jumping: the box knows its shape before
       * the file arrives, so nothing below it ever has to move.
       *
       * Passed as a custom property rather than `aspectRatio` directly because the
       * stylesheet needs it twice — once to set the shape and once to work out the
       * widest the box may be before it would grow taller than the screen.
       */
      style={{ '--media-ratio': aspectRatio(post) }}
    >
      {isVideo ? (
        <PostVideo post={post} size={size} onFailed={() => setFailed(true)} />
      ) : (
        <PostImage post={post} size={size} onFailed={() => setFailed(true)} />
      )}
    </div>
  )
}
