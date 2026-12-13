import { useState } from 'react'
import { Navigate } from 'react-router-dom'
import { api } from '../api'
import { useApp } from '../AppContext'
import { ProfileSection } from '../components/Address'

export default function Account() {
  const { user, notify } = useApp()
  const [busy, setBusy] = useState(false)
  if (!user) return <Navigate to="/login" replace />
  const save = async e => {
    e.preventDefault(); const f = e.target; setBusy(true)
    try { await api('/api/account/password', { method: 'POST', body: Object.fromEntries(new FormData(f)) }); notify('Password changed'); f.reset() }
    catch (x) { notify(x.message, true) }
    setBusy(false)
  }
  return <div className="wrap" style={{ maxWidth: 480, padding: '32px 16px' }}>
    <ProfileSection />
    <h2 className="h">Change password</h2>
    <form className="card" onSubmit={save}>
      <label>Current password</label><input type="password" name="currentPassword" required autoComplete="current-password" />
      <label>New password</label><input type="password" name="newPassword" required minLength={8} maxLength={72} autoComplete="new-password" />
      <button className="btn" style={{ marginTop: 14 }} disabled={busy}>{busy ? 'Saving…' : 'Change password'}</button>
    </form>
  </div>
}