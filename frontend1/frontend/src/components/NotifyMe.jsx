import { useState } from 'react'
import { api } from '../api'
import { useApp } from '../AppContext'

export default function NotifyMe({ id }) {
  const { user, notify } = useApp()
  const [done, setDone] = useState(null)
  const ask = async () => {
    if (!user) return notify('Please sign in to get an alert', true)
    try { await api(`/api/products/${id}/notify-me`, { method: 'POST' }); setDone(id); notify('We will email you') }
    catch (x) { notify(x.message, true) }
  }
  return <button type="button" className="btn o" disabled={done === id} onClick={ask}>
    {done === id ? 'We will email you when it is back' : 'Notify me when in stock'}</button>
}
