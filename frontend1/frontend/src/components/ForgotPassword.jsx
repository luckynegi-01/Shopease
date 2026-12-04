import { useEffect, useRef, useState } from 'react'
import { Link, Navigate, useNavigate } from 'react-router-dom'
import { api } from '../api'
import { useApp } from '../AppContext'
import { digits, flow, maskEmail, strength } from '../Forgot'
import './Forgot.css'

const Steps = ({ at }) => <ol className="fsteps" aria-label="Progress">
  {['Email', 'Code', 'New password'].map((t, i) => <li key={t} className={i < at ? 'done' : i === at ? 'now' : ''} aria-current={i === at ? 'step' : undefined}><span>{i < at ? '✓' : i + 1}</span>{t}</li>)}
</ol>

/* ---------- Step 1: email ---------- */
export function ForgotPassword() {
  const { notify } = useApp(), nav = useNavigate(), [email, setEmail] = useState(flow.email()), [busy, setBusy] = useState(false)
  async function submit(e) {
    e.preventDefault(); if (busy) return
    const em = email.trim().toLowerCase(); setBusy(true)
    try {
      await api('/api/auth/forgot-password', { method: 'POST', body: { email: em } })
      flow.setEmail(em); flow.setToken(''); flow.markSent()
      notify('If this email is registered, a code is on its way.'); nav('/verify-code')
    } catch (x) {
      // Code abhi-abhi isi session mein bhej chuke hain: user ko seedha code wale page par le jao
      if (/wait a minute/i.test(x.message) && flow.email() === em) { notify('A code was just sent. Check your inbox (and Spam), then enter it.'); nav('/verify-code') }
      else notify(x.message, true)
    } finally { setBusy(false) }
  }
  return <div className="wrap"><div className="authx">
    <Steps at={0} />
    <h2>Forgot Password</h2>
    <p className="sub2">Enter your account email. We will send a 6-digit code to it.</p>
    <form onSubmit={submit} noValidate={false}>
      <label htmlFor="fe">Email Address</label>
      <input id="fe" type="email" required autoFocus autoComplete="email" placeholder="you@gmail.com" value={email} onChange={e => setEmail(e.target.value)} />
      <button className="go" disabled={busy || !email.trim()}>{busy ? 'Sending…' : 'Send Code'}</button>
    </form>
    <p className="rowc"><Link className="lnk" to="/login">← Back to Login</Link></p>
  </div></div>
}

/* ---------- Step 2: 6-digit code ---------- */
export function VerifyCode() {
  const { notify } = useApp(), nav = useNavigate(), email = flow.email()
  const [d, setD] = useState(Array(6).fill('')), [busy, setBusy] = useState(false), [left, setLeft] = useState(flow.cooldown()), refs = useRef([])
  const code = d.join('')
  useEffect(() => { refs.current[0]?.focus() }, [])
  useEffect(() => { if (left <= 0) return; const t = setTimeout(() => setLeft(l => l - 1), 1000); return () => clearTimeout(t) }, [left])
  if (!email) return <Navigate to="/forgot-password" replace />

  const fill = (v, start) => {
    const n = [...d]; v.split('').forEach((c, k) => { if (start + k < 6) n[start + k] = c })
    setD(n); refs.current[Math.min(start + v.length, 5)]?.focus()
  }
  const change = (i, e) => {
    const v = digits(e.target.value)
    if (!v) { setD(p => p.map((x, k) => k === i ? '' : x)); return }
    if (v.length > 1) return fill(v, i)
    setD(p => p.map((x, k) => k === i ? v : x)); if (i < 5) refs.current[i + 1]?.focus()
  }
  const key = (i, e) => {
    if (e.key === 'Backspace' && !d[i] && i > 0) refs.current[i - 1]?.focus()
    if (e.key === 'ArrowLeft' && i > 0) refs.current[i - 1]?.focus()
    if (e.key === 'ArrowRight' && i < 5) refs.current[i + 1]?.focus()
  }
  const paste = e => { const v = digits(e.clipboardData.getData('text')); if (v) { e.preventDefault(); fill(v, 0) } }
  const clearBoxes = () => { setD(Array(6).fill('')); refs.current[0]?.focus() }

  async function submit(e) {
    e.preventDefault(); if (busy || code.length !== 6) return; setBusy(true)
    try {
      const r = await api('/api/auth/verify-reset-code', { method: 'POST', body: { email, code } })
      flow.setToken(r.resetToken); nav('/reset-password')
    } catch (x) { notify(x.message, true); clearBoxes() } finally { setBusy(false) }
  }
  async function resend() {
    if (left > 0 || busy) return; setBusy(true)
    try {
      await api('/api/auth/forgot-password', { method: 'POST', body: { email } })
      flow.markSent(); setLeft(60); clearBoxes(); notify('A new code has been sent.')
    } catch (x) { notify(x.message, true) } finally { setBusy(false) }
  }
  return <div className="wrap"><div className="authx">
    <Steps at={1} />
    <h2>Enter Code</h2>
    <p className="sub2">We sent a 6-digit code to <b>{maskEmail(email)}</b>. It expires in 10 minutes.</p>
    <form onSubmit={submit}>
      <div className="otp" onPaste={paste} role="group" aria-label="6 digit code">
        {d.map((v, i) => <input key={i} ref={el => refs.current[i] = el} className={v ? 'fill' : ''} value={v} inputMode="numeric" pattern="[0-9]*"
          autoComplete={i === 0 ? 'one-time-code' : 'off'} aria-label={`Digit ${i + 1}`} onChange={e => change(i, e)} onKeyDown={e => key(i, e)} onFocus={e => e.target.select()} />)}
      </div>
      <button className="go" disabled={busy || code.length !== 6}>{busy ? 'Checking…' : 'Verify Code'}</button>
    </form>
    <p className="rowc">Did not get it? <button type="button" className="lnk" onClick={resend} disabled={left > 0 || busy}>{left > 0 ? `Resend in ${left}s` : 'Resend code'}</button></p>
    <p className="rowc"><Link className="lnk" to="/forgot-password">Wrong email?</Link> · check your Spam folder too</p>
  </div></div>
}

/* ---------- Step 3: new password (2 times) ---------- */
export function ResetPassword() {
  const { notify } = useApp(), nav = useNavigate(), token = flow.token()
  const [pw, setPw] = useState(''), [pw2, setPw2] = useState(''), [show, setShow] = useState(false), [busy, setBusy] = useState(false)
  if (!token) return <Navigate to="/forgot-password" replace />
  const st = strength(pw), mismatch = pw2 !== '' && pw !== pw2, ok = pw.length >= 8 && pw === pw2
  async function submit(e) {
    e.preventDefault(); if (busy || !ok) return; setBusy(true)
    try {
      await api('/api/auth/reset-password', { method: 'POST', body: { resetToken: token, newPassword: pw } })
      flow.clear(); notify('Password updated! Please log in with your new password.'); nav('/login')
    } catch (x) {
      notify(x.message, true)
      if (/expired|start again/i.test(x.message)) { flow.setToken(''); nav('/forgot-password') }
    } finally { setBusy(false) }
  }
  const type = show ? 'text' : 'password'
  return <div className="wrap"><div className="authx">
    <Steps at={2} />
    <h2>New Password</h2>
    <p className="sub2">Choose a new password for your account.</p>
    <form onSubmit={submit}>
      <label htmlFor="np">New Password</label>
      <div className="pwf"><input id="np" type={type} required minLength={8} autoFocus autoComplete="new-password" placeholder="At least 8 characters" value={pw} onChange={e => setPw(e.target.value)} />
        <button type="button" onClick={() => setShow(!show)} aria-label={show ? 'Hide passwords' : 'Show passwords'}>{show ? 'Hide' : 'Show'}</button></div>
      {pw && <><div className={'meter s' + st.score} aria-hidden="true"><i /><i /><i /><i /></div><span className="hint">Strength: {st.label}</span></>}
      <label htmlFor="np2">Confirm New Password</label>
      <input id="np2" type={type} required minLength={8} autoComplete="new-password" placeholder="Re-enter new password" value={pw2} onChange={e => setPw2(e.target.value)} aria-invalid={mismatch} />
      {mismatch && <span className="hint bad">Passwords do not match</span>}
      <button className="go" disabled={busy || !ok}>{busy ? 'Saving…' : 'Reset Password'}</button>
    </form>
  </div></div>
}