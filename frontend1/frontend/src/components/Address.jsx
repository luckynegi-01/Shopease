import { useState } from 'react'
import { Link } from 'react-router-dom'
import { api, list, useLoad } from '../api'
import { useApp } from '../AppContext'

const format = a => `${a.name}, ${a.line}, ${a.city}, ${a.state} - ${a.pincode}. Phone: ${a.phone}`
const FIELDS = [['name', 'Full name', 80], ['phone', 'Mobile number', 10], ['line', 'House, street, area', 150],
  ['city', 'City', 60], ['state', 'State', 60], ['pincode', 'PIN code', 6]]

// Checkout: saved address chuno ya naya type karo
export function AddressPicker() {
  const { data } = useLoad(() => api('/api/account/addresses'), [])
  const [text, setText] = useState('')
  const saved = list(data)
  return <>
    {saved.length > 0 && <select defaultValue="" onChange={e => setText(e.target.value)} aria-label="Saved address">
      <option value="">Choose a saved address</option>{saved.map(a => <option key={a.id} value={format(a)}>{format(a)}</option>)}</select>}
    <textarea name="shippingAddress" rows="3" required minLength={10} placeholder="House, street, city, PIN" value={text} onChange={e => setText(e.target.value)} />
    <p><Link to="/account">Manage saved addresses</Link></p>
  </>
}

export function ProfileSection() {
  const { notify } = useApp()
  const profile = useLoad(() => api('/api/account/profile'), []), saved = useLoad(() => api('/api/account/addresses'), [])
  const run = async (fn, msg, src) => {
    try { await fn(); notify(msg); src.reload(); return true } catch (x) { notify(x.message, true); return false }
  }
  const body = f => Object.fromEntries(new FormData(f))
  return <>
    <h2 className="h">My profile</h2>
    {profile.data?.email && <form className="card" onSubmit={e => { e.preventDefault(); run(() => api('/api/account/profile', { method: 'PATCH', body: body(e.target) }), 'Profile saved', profile) }}>
      <label>Email</label><input value={profile.data.email} readOnly />
      <label>Name</label><input name="name" defaultValue={profile.data.name} required maxLength={80} />
      <button className="btn" style={{ marginTop: 14 }}>Save</button>
    </form>}
    <h2 className="h" style={{ marginTop: 24 }}>Saved addresses</h2>
    {list(saved.data).map(a => <div key={a.id} className="card" style={{ marginBottom: 10 }}>{format(a)}{' '}
      <button className="btn s d" onClick={() => run(() => api('/api/account/addresses/' + a.id, { method: 'DELETE' }), 'Address removed', saved)}>Remove</button></div>)}
    <form className="card" style={{ marginBottom: 24 }} onSubmit={async e => {
      e.preventDefault(); const f = e.target
      if (await run(() => api('/api/account/addresses', { method: 'POST', body: body(f) }), 'Address saved', saved)) f.reset()
    }}>
      {FIELDS.map(([name, label, max]) => <div key={name}><label>{label}</label><input name={name} required maxLength={max} /></div>)}
      <button className="btn" style={{ marginTop: 14 }}>Add address</button>
    </form>
  </>
}
