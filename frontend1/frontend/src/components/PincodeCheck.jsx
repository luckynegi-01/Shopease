import { useState } from 'react'
import { api } from '../api'

export default function PincodeCheck({ onAvailable }) {
  const [pin, setPin] = useState(''), [msg, setMsg] = useState(null), [busy, setBusy] = useState(false)
  const check = async e => {
    e.preventDefault(); setBusy(true)
    try {
      const r = await api('/api/delivery/' + pin)
      if (!r.available) setMsg({ bad: true, text: 'Delivery is not available for this PIN code' })
      else {
        setMsg({ text: r.configured ? `Delivery available, in about ${r.days} day${r.days > 1 ? 's' : ''}` : 'Delivery available' })
        if (onAvailable) await onAvailable()
      }
    } catch (x) { setMsg({ bad: true, text: x.message }) }
    finally { setBusy(false) }
  }
  return <form onSubmit={check} style={{ margin: '10px 0' }}>
    <label>Check delivery</label>
    <div style={{ display: 'flex', gap: 8, maxWidth: 320 }}>
      <input inputMode="numeric" pattern="[1-9][0-9]{5}" maxLength={6} required placeholder="PIN code" value={pin}
        onChange={e => { setPin(e.target.value.replace(/\D/g, '')); setMsg(null) }} />
      <button className="btn s o" disabled={busy}>Check</button>
    </div>
    {msg && <p role="status" style={{ color: msg.bad ? 'var(--bad)' : 'inherit' }}>{msg.text}</p>}
  </form>
}
