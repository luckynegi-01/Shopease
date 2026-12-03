import { useState } from 'react'
import { Link } from 'react-router-dom'
import { useApp } from '../AppContext'
export default function Auth({ mode }) {
  const { login, notify } = useApp(), reg = mode === 'register', [busy, setBusy] = useState(false), [pw, setPw] = useState(''), [pw2, setPw2] = useState('')
  const mismatch = reg && pw2 !== '' && pw !== pw2
  async function submit(e) {
    e.preventDefault()
    const d = Object.fromEntries(new FormData(e.target))
    if (reg && d.password !== d.confirmPassword) return notify('Passwords do not match', true)
    delete d.confirmPassword; setBusy(true)
    try { await login(d, reg) } catch (x) { notify(x.message, true) } finally { setBusy(false) }
  }
  return <div className="wrap"><div className="authx" key={mode}>
    <div className="tabs" role="tablist">
      <Link to="/login" role="tab" aria-selected={!reg} className={!reg ? 'on' : ''}>Login</Link>
      <Link to="/register" role="tab" aria-selected={reg} className={reg ? 'on' : ''}>Sign Up</Link>
    </div>
    <h2>{reg ? 'Sign Up' : 'Login'}</h2>
    <p className="sub2">{reg ? 'Create a new account. It only takes a minute.' : 'Welcome back! Log in to continue.'}</p>
    <form onSubmit={submit}>
      {reg && <><label>Full Name</label><input name="name" placeholder="John Doe" required minLength={2} autoComplete="name" /></>}
      <label>Email Address</label><input name="email" type="email" placeholder="you@example.com" required autoComplete="email" />
      <label>Password</label><input name="password" type="password" placeholder={reg ? 'Create a password' : 'Enter your password'} required minLength={reg ? 8 : 1} autoComplete={reg ? 'new-password' : 'current-password'} value={pw} onChange={e => setPw(e.target.value)} />
      {!reg && <Link className="flink" to="/forgot-password">Forgot password?</Link>}
      {reg && <><label>Confirm Password</label><input name="confirmPassword" type="password" placeholder="Re-enter password" required minLength={8} autoComplete="new-password" value={pw2} onChange={e => setPw2(e.target.value)} aria-invalid={mismatch} />
        {mismatch && <small style={{ color: 'var(--bad)' }}>Passwords do not match</small>}
        <label>I want to</label><select name="role"><option value="customer">Shop (customer)</option><option value="merchant">Sell (merchant)</option></select></>}
      <button className="go" disabled={busy || mismatch}>{busy ? 'Please wait…' : reg ? 'Create Account' : 'Log In'}</button>
    </form>
  </div></div>
}
