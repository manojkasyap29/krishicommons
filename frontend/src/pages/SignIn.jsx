import { useState } from 'react'
import { Link, useLocation, useNavigate } from 'react-router-dom'
import { api } from '../lib/api'
import { useAuth } from '../lib/auth'
import { useDocumentTitle } from '../lib/hooks'
import { ROLES } from '../lib/labels'
import { Field, Notice, SmartImage } from '../components/ui'

const PERSONAS = [
  {
    handle: 'dr_anita_kvk',
    name: 'Dr. Anita Sharma',
    role: 'KVK horticulture scientist',
    why: 'Moderator — can review reports and convert discussions into knowledge cards.',
  },
  {
    handle: 'ramesh_kolar',
    name: 'Ramesh Gowda',
    role: 'Tomato and ragi farmer, Kolar',
    why: 'Practitioner — posts field notes and questions from his own plots.',
  },
  {
    handle: 'priya_terrace',
    name: 'Priya Menon',
    role: 'Home grower, Bengaluru',
    why: 'Home-scale contributor documenting an 80 sq ft terrace.',
  },
  {
    handle: 'suresh_fisher',
    name: 'Suresh Kumar',
    role: 'Inland fisher, Alappuzha',
    why: 'Allied domain — fisheries and pond water quality.',
  },
]

export default function SignIn() {
  useDocumentTitle('Sign in')
  const { signIn, verify } = useAuth()
  const navigate = useNavigate()
  const location = useLocation()
  const from = location.state?.from || '/'

  const [step, setStep] = useState('identify')
  const [identifier, setIdentifier] = useState('')
  const [code, setCode] = useState('')
  const [displayName, setDisplayName] = useState('')
  const [role, setRole] = useState('home_grower')
  const [state, setState] = useState('')
  const [district, setDistrict] = useState('')
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState(null)
  const [otpNote, setOtpNote] = useState(null)

  async function sendCode(e) {
    e.preventDefault()
    if (!identifier.trim()) {
      setError('Enter a phone number or any name to continue.')
      return
    }
    setBusy(true)
    setError(null)
    try {
      const result = await api.requestOtp(identifier.trim())
      setOtpNote(result.message)
      setStep('verify')
    } catch (err) {
      setError(err.message)
    } finally {
      setBusy(false)
    }
  }

  async function confirm(e) {
    e.preventDefault()
    setBusy(true)
    setError(null)
    try {
      await verify({
        phone: identifier.trim(),
        code: code.trim() || '000000',
        displayName: displayName.trim() || undefined,
        role,
        state: state.trim() || undefined,
        district: district.trim() || undefined,
      })
      navigate(from, { replace: true })
    } catch (err) {
      setError(err.message)
    } finally {
      setBusy(false)
    }
  }

  async function asPersona(handle) {
    setBusy(true)
    setError(null)
    try {
      await signIn({ identifier: handle })
      navigate(from, { replace: true })
    } catch (err) {
      setError(err.message)
    } finally {
      setBusy(false)
    }
  }

  return (
    <div className="wrap">
      <div className="split rise">
        <div style={{ maxWidth: 520 }}>
          <p className="eyebrow">Join the commons</p>
          <h1>Sign in to contribute</h1>
          <p className="lead" style={{ marginTop: 10 }}>
            Reading is open to everyone. Signing in lets you ask questions, document what
            happened on your land or water, and help turn good discussions into lasting
            knowledge.
          </p>

          <div style={{ margin: '20px 0 24px' }}>
            <Notice kind="warn">
              <span className="strong">Demo mode.</span> This build uses dummy
              authentication — any phone number, name or text signs you in, and any code is
              accepted. No SMS is sent and nothing is verified.
            </Notice>
          </div>

          {step === 'identify' ? (
            <form className="stack" onSubmit={sendCode}>
              <Field
                label="Phone number, or any name"
                hint="In the real product this is a phone number verified by SMS one-time code."
                htmlFor="identifier"
                error={error}
              >
                <input
                  id="identifier"
                  className="input"
                  value={identifier}
                  onChange={(e) => setIdentifier(e.target.value)}
                  placeholder="9876543210, or type anything"
                  autoComplete="off"
                />
              </Field>
              <div>
                <button type="submit" className="btn btn-primary" disabled={busy}>
                  {busy ? 'Sending code…' : 'Continue'}
                </button>
              </div>
            </form>
          ) : (
            <form className="stack" onSubmit={confirm}>
              {otpNote && <Notice>{otpNote}</Notice>}

              <Field label="One-time code" hint="Any value is accepted in demo mode." htmlFor="code">
                <input
                  id="code"
                  className="input"
                  value={code}
                  onChange={(e) => setCode(e.target.value)}
                  placeholder="Enter anything"
                  autoComplete="off"
                />
              </Field>

              <div className="grid cols-2" style={{ gap: 14 }}>
                <Field label="Your name" htmlFor="name">
                  <input
                    id="name"
                    className="input"
                    value={displayName}
                    onChange={(e) => setDisplayName(e.target.value)}
                    placeholder="Optional"
                  />
                </Field>
                <Field label="You are a" htmlFor="role">
                  <select
                    id="role"
                    className="select"
                    value={role}
                    onChange={(e) => setRole(e.target.value)}
                  >
                    {Object.entries(ROLES).map(([key, label]) => (
                      <option key={key} value={key}>
                        {label}
                      </option>
                    ))}
                  </select>
                </Field>
                <Field label="State" htmlFor="state">
                  <input
                    id="state"
                    className="input"
                    value={state}
                    onChange={(e) => setState(e.target.value)}
                    placeholder="Karnataka"
                  />
                </Field>
                <Field
                  label="District"
                  hint="District only — never an exact location."
                  htmlFor="district"
                >
                  <input
                    id="district"
                    className="input"
                    value={district}
                    onChange={(e) => setDistrict(e.target.value)}
                    placeholder="Kolar"
                  />
                </Field>
              </div>

              {error && <span className="err">{error}</span>}

              <div className="row" style={{ gap: 10 }}>
                <button type="submit" className="btn btn-primary" disabled={busy}>
                  {busy ? 'Signing in…' : 'Sign in'}
                </button>
                <button
                  type="button"
                  className="btn btn-quiet"
                  onClick={() => {
                    setStep('identify')
                    setError(null)
                  }}
                >
                  Back
                </button>
              </div>
            </form>
          )}

          <hr />

          <h3 style={{ fontSize: '1.05rem' }}>Or look around as a seeded contributor</h3>
          <p className="small muted">
            The pilot data includes real-looking contributors from different roles and
            districts. Signing in as one is the quickest way to see what each role can do.
          </p>

          <div className="stack-sm" style={{ marginTop: 14 }}>
            {PERSONAS.map((p) => (
              <button
                key={p.handle}
                type="button"
                className="choice"
                onClick={() => asPersona(p.handle)}
                disabled={busy}
              >
                <span className="choice-title">
                  {p.name} · <span className="muted" style={{ fontWeight: 400 }}>{p.role}</span>
                </span>
                <span className="choice-desc">{p.why}</span>
              </button>
            ))}
          </div>
        </div>

        <aside className="stack">
          <div className="card">
            <SmartImage
              src="https://images.unsplash.com/photo-1600150806237-a7dffed6b53c?auto=format&fit=crop&w=900&q=80"
              alt="People working together in a green field beside water"
              ratio="ratio-card"
            />
            <div className="card-pad">
              <h4>What your profile holds</h4>
              <p className="small muted" style={{ marginBottom: 0 }}>
                A pseudonym is fine. What stays attached to you is your contribution history —
                the questions, field notes and reviews you have made. Reputation comes from
                documented contribution, not from followers.
              </p>
            </div>
          </div>

          <div className="panel">
            <h4>Privacy, by default</h4>
            <ul className="small muted" style={{ margin: '8px 0 0', paddingLeft: '1.1em' }}>
              <li>Location is held at district level. There is no exact-location field.</li>
              <li>Your phone number is never shown on any profile or post.</li>
              <li>Photos you upload have their metadata, including GPS, stripped on upload.</li>
            </ul>
          </div>
        </aside>
      </div>

      <p className="small muted" style={{ marginTop: 32 }}>
        Not ready to sign in? <Link to="/explore">Browse the discussions</Link> or read{' '}
        <Link to="/about">what this commons is for</Link>.
      </p>
    </div>
  )
}
