import { useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import { api } from '../api'
import { useApp } from '../AppContext'
import { digits, maskEmail } from '../Forgot'
import GoogleButton from '../components/GoogleButton'
import '../components/Forgot.css'

const Eye = ({ off }) => <svg width="22" height="22" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">
  {off ? <><path d="M17.94 17.94A10.07 10.07 0 0 1 12 20c-7 0-11-8-11-8a18.45 18.45 0 0 1 5.06-5.94" /><path d="M9.9 4.24A9.12 9.12 0 0 1 12 4c7 0 11 8 11 8a18.5 18.5 0 0 1-2.16 3.19" /><path d="M14.12 14.12a3 3 0 1 1-4.24-4.24" /><path d="M1 1l22 22" /></>
    : <><path d="M1 12s4-8 11-8 11 8 11 8-4 8-11 8-11-8-11-8z" /><circle cx="12" cy="12" r="3" /></>}
</svg>

/** Password box with a show/hide eye button. */
function PwField({ label, ...p }) {
  const [show, setShow] = useState(false)
  return <><label>{label}</label>
    <div className="pwe"><input {...p} type={show ? 'text' : 'password'} />
      <button type="button" className="eyebtn" onClick={() => setShow(!show)} aria-label={show ? 'Hide password' : 'Show password'} aria-pressed={show}><Eye off={show} /></button></div></>
}

const Steps = ({ at }) => <ol className="fsteps" aria-label="Progress">
  {['Details', 'Verify OTP', 'Password'].map((t, i) => <li key={t} className={i < at ? 'done' : i === at ? 'now' : ''} aria-current={i === at ? 'step' : undefined}><span>{i < at ? '✓' : i + 1}</span>{t}</li>)}
</ol>

function Tabs({ reg }) {
  return <div className="tabs" role="tablist">
    <Link to="/login" role="tab" aria-selected={!reg} className={!reg ? 'on' : ''}>Login</Link>
    <Link to="/register" role="tab" aria-selected={reg} className={reg ? 'on' : ''}>Sign Up</Link>
  </div>
}

function Login() {
  const { login, notify } = useApp(), [busy, setBusy] = useState(false)
  async function submit(e) {
    e.preventDefault(); if (busy) return
    const d = Object.fromEntries(new FormData(e.target)); setBusy(true)
    try { await login(d, false) } catch (x) { notify(x.message, true) } finally { setBusy(false) }
  }
  return <div className="wrap"><div className="authx" key="login">
    <Tabs reg={false} />
    <h2>Login</h2>
    <p className="sub2">Welcome back! Log in to continue.</p>
    <form onSubmit={submit}>
      <label>Email Address</label><input name="email" type="email" placeholder="you@example.com" required autoComplete="email" />
      <PwField label="Password" name="password" placeholder="Enter your password" required autoComplete="current-password" />
      <Link className="flink" to="/forgot-password">Forgot password?</Link>
      <button className="go" disabled={busy}>{busy ? 'Please wait…' : 'Log In'}</button>
    </form>
    <GoogleButton />
  </div></div>
}

function Register() {
  const { login, notify } = useApp()
  const [step, setStep] = useState(0), [busy, setBusy] = useState(false), [left, setLeft] = useState(0)
  const [f, setF] = useState({ name: '', email: '', role: 'customer' }), [code, setCode] = useState(''), [token, setToken] = useState('')
  const [pw, setPw] = useState(''), [pw2, setPw2] = useState('')
  const mismatch = pw2 !== '' && pw !== pw2

  useEffect(() => { if (left <= 0) return; const t = setTimeout(() => setLeft(left - 1), 1000); return () => clearTimeout(t) }, [left])

  async function sendOtp(e) {
    e?.preventDefault(); if (busy) return
    const email = f.email.trim().toLowerCase(); setBusy(true)
    try {
      await api('/api/auth/signup/send-otp', { method: 'POST', body: { name: f.name.trim(), email } })
      setF({ ...f, email }); setCode(''); setLeft(60); setStep(1); notify('OTP sent! Check your inbox (and Spam).')
    } catch (x) {
      if (/wait a minute/i.test(x.message) && step === 1) notify(x.message, true)
      else if (/wait a minute/i.test(x.message)) { setF({ ...f, email }); setStep(1); notify('An OTP was just sent. Enter it below.') }
      else notify(x.message, true)
    } finally { setBusy(false) }
  }

  async function verify(e) {
    e.preventDefault(); if (busy) return; setBusy(true)
    try {
      const r = await api('/api/auth/signup/verify-otp', { method: 'POST', body: { email: f.email, code } })
      setToken(r.signupToken); setStep(2); notify('Email verified! Now set your password.')
    } catch (x) { notify(x.message, true); setCode('') } finally { setBusy(false) }
  }

  async function create(e) {
    e.preventDefault(); if (busy) return
    if (pw !== pw2) return notify('Passwords do not match', true)
    setBusy(true)
    try { await login({ name: f.name.trim(), email: f.email, password: pw, role: f.role, signupToken: token }, true) }
    catch (x) { notify(x.message, true); if (/verify your email/i.test(x.message)) { setToken(''); setStep(0) } }
    finally { setBusy(false) }
  }

  return <div className="wrap"><div className="authx" key="register">
    <Tabs reg />
    <h2>Sign Up</h2>
    <p className="sub2">Create a new account. It only takes a minute.</p>
    <Steps at={step} />

    {step === 0 && <form onSubmit={sendOtp}>
      <label>Full Name</label><input placeholder="John Doe" required minLength={2} autoComplete="name" value={f.name} onChange={e => setF({ ...f, name: e.target.value })} />
      <label>Email Address</label><input type="email" placeholder="you@gmail.com" required autoComplete="email" value={f.email} onChange={e => setF({ ...f, email: e.target.value })} />
      <label>I want to</label><select value={f.role} onChange={e => setF({ ...f, role: e.target.value })}><option value="customer">Shop (customer)</option><option value="merchant">Sell (merchant)</option></select>
      <button className="go" disabled={busy}>{busy ? 'Sending OTP…' : 'Send OTP'}</button>
      <GoogleButton />
    </form>}

    {step === 1 && <form onSubmit={verify}>
      <p className="sub2" style={{ marginTop: 0 }}>We sent a 6-digit OTP to <b>{maskEmail(f.email)}</b></p>
      <label>Enter OTP</label>
      <input inputMode="numeric" autoComplete="one-time-code" autoFocus placeholder="••••••" maxLength={6} required value={code} onChange={e => setCode(digits(e.target.value))} style={{ letterSpacing: 8, textAlign: 'center', fontSize: 22 }} />
      <button className="go" disabled={busy || code.length !== 6}>{busy ? 'Verifying…' : 'Verify OTP'}</button>
      <p className="rowc">
        <button type="button" className="lnk" style={{ background: 'none', border: 0, cursor: left || busy ? 'not-allowed' : 'pointer' }} disabled={left > 0 || busy} onClick={sendOtp}>{left > 0 ? `Resend OTP in ${left}s` : 'Resend OTP'}</button>
        {' · '}
        <button type="button" className="lnk" style={{ background: 'none', border: 0, cursor: 'pointer' }} onClick={() => setStep(0)}>Change email</button>
      </p>
    </form>}

    {step === 2 && <form onSubmit={create}>
      <p className="sub2" style={{ marginTop: 0 }}>✓ <b>{maskEmail(f.email)}</b> is verified</p>
      <PwField label="Password" placeholder="Create a password" required minLength={8} autoComplete="new-password" autoFocus value={pw} onChange={e => setPw(e.target.value)} />
      <PwField label="Confirm Password" placeholder="Re-enter password" required minLength={8} autoComplete="new-password" value={pw2} onChange={e => setPw2(e.target.value)} aria-invalid={mismatch} />
      {mismatch && <small style={{ color: 'var(--bad)' }}>Passwords do not match</small>}
      <button className="go" disabled={busy || mismatch || pw.length < 8}>{busy ? 'Please wait…' : 'Create Account'}</button>
    </form>}
  </div></div>
}

export default function Auth({ mode }) {
  return mode === 'register' ? <Register /> : <Login />
}