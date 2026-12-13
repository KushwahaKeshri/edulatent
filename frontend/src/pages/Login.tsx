import { useState } from 'react'
import { ApiError } from '../api'
import { useAuth } from '../auth'
import { Field, Logo, Message } from '../components/ui'

const DEMO = [
  { label: 'School admin', email: 'admin@sunrise.test', password: 'Test@12345' },
  { label: 'Teacher (Class 5 A)', email: 'teacher@sunrise.test', password: 'Test@12345' },
  { label: "Parent (Aarav's father)", email: 'parent.aarav@sunrise.test', password: 'Test@12345' },
  { label: 'Platform owner', email: 'owner@edutenant.in', password: 'Owner@12345' },
]

export default function Login() {
  const { signIn } = useAuth()
  const [email, setEmail] = useState('')
  const [password, setPassword] = useState('')
  const [error, setError] = useState('')
  const [busy, setBusy] = useState(false)

  async function submit(event: React.FormEvent) {
    event.preventDefault()
    setBusy(true)
    setError('')
    try {
      await signIn(email.trim(), password)
    } catch (cause) {
      setError(cause instanceof ApiError ? cause.message : 'Could not sign in')
    } finally {
      setBusy(false)
    }
  }

  function useDemo(demo: (typeof DEMO)[number]) {
    setEmail(demo.email)
    setPassword(demo.password)
    setError('')
  }

  return (
    <div className="signin">
      <form className="signin-card" onSubmit={submit}>
        <div className="signin-mark">
          <Logo size={34} />
          <span>EduTenant</span>
        </div>

        <h1>Sign in</h1>
        <p className="signin-sub">School management for the whole school, in one place.</p>

        <Message kind="bad">{error}</Message>

        <Field label="Email">
          <input
            type="email"
            autoComplete="username"
            value={email}
            onChange={(event) => setEmail(event.target.value)}
            required
            autoFocus
          />
        </Field>

        <Field label="Password">
          <input
            type="password"
            autoComplete="current-password"
            value={password}
            onChange={(event) => setPassword(event.target.value)}
            required
          />
        </Field>

        <button className="btn-primary" type="submit" disabled={busy} style={{ width: '100%', justifyContent: 'center' }}>
          {busy ? 'Signing in…' : 'Sign in'}
        </button>

        <div className="signin-demo">
          <b>Trying it out?</b> Tap a role to fill in the demo sign-in:
          <div className="demo-grid">
            {DEMO.map((demo) => (
              <button type="button" key={demo.email} onClick={() => useDemo(demo)}>
                {demo.label}
              </button>
            ))}
          </div>
        </div>
      </form>
    </div>
  )
}
