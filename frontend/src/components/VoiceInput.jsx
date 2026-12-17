import { useEffect, useRef, useState } from 'react'
import { Icons } from './ui'

/**
 * Speech-to-text for the composer, using the browser's own recognition engine.
 *
 * This matters more here than in most products: a great deal of the knowledge worth
 * preserving belongs to people who would never type several paragraphs, in a script they
 * may not type comfortably. Nothing is uploaded for recognition by us — it is the
 * browser's engine, and the text lands in the box for the author to correct before posting.
 */

const SPEECH_LOCALES = {
  en: 'en-IN',
  hi: 'hi-IN',
  kn: 'kn-IN',
  ml: 'ml-IN',
  mr: 'mr-IN',
  ta: 'ta-IN',
  te: 'te-IN',
}

export function speechSupported() {
  return typeof window !== 'undefined' &&
    Boolean(window.SpeechRecognition || window.webkitSpeechRecognition)
}

export default function VoiceInput({ language = 'en', onText, label = 'Dictate' }) {
  const [listening, setListening] = useState(false)
  const [error, setError] = useState(null)
  const recognitionRef = useRef(null)
  const supported = speechSupported()

  useEffect(() => {
    return () => {
      try {
        recognitionRef.current?.stop()
      } catch {
        /* already stopped */
      }
    }
  }, [])

  if (!supported) return null

  function toggle() {
    if (listening) {
      try {
        recognitionRef.current?.stop()
      } catch {
        /* ignore */
      }
      setListening(false)
      return
    }

    const Recognition = window.SpeechRecognition || window.webkitSpeechRecognition
    const recognition = new Recognition()
    recognition.lang = SPEECH_LOCALES[language] || 'en-IN'
    recognition.continuous = true
    recognition.interimResults = false

    recognition.onresult = (event) => {
      let text = ''
      for (let i = event.resultIndex; i < event.results.length; i += 1) {
        if (event.results[i].isFinal) text += event.results[i][0].transcript
      }
      if (text.trim()) onText(text.trim())
    }

    recognition.onerror = (event) => {
      setError(
        event.error === 'not-allowed'
          ? 'Microphone access was blocked. Allow it in your browser to dictate.'
          : event.error === 'no-speech'
            ? 'Nothing was heard. Try again, a little closer to the microphone.'
            : 'Dictation stopped unexpectedly.',
      )
      setListening(false)
    }

    recognition.onend = () => setListening(false)

    try {
      recognition.start()
      recognitionRef.current = recognition
      setError(null)
      setListening(true)
    } catch {
      setError('Dictation could not start.')
    }
  }

  return (
    <div className="stack-sm">
      <div className="row-wrap" style={{ gap: 8 }}>
        <button
          type="button"
          className={`btn btn-sm${listening ? ' on' : ''}`}
          onClick={toggle}
          aria-pressed={listening}
        >
          {Icons.mic(14)} {listening ? 'Listening — tap to stop' : label}
        </button>
        {listening && (
          <span className="tiny dim">
            Speak normally. The text appears in the box; correct it before posting.
          </span>
        )}
      </div>
      {error && <span className="err">{error}</span>}
    </div>
  )
}
