import { useState } from 'react'
import { api, useLoad } from '../api'
import { useApp } from '../AppContext'
import LiveTracking from './LiveTracking'

const STEPS = [['PENDING', 'Placed'], ['CONFIRMED', 'Confirmed'], ['SHIPPED', 'Shipped'], ['DELIVERED', 'Delivered']]
const day = d => d ? new Date(d).toLocaleDateString('en-IN', { day: 'numeric', month: 'short' }) : ''

function Details({ id, status, seller }) {
  const { notify } = useApp()
  const { data: t, error, reload } = useLoad(() => api(`/api/orders/${id}/tracking`), [id, status])
  if (error) return <p>{error}</p>
  if (!t?.status) return <p>Loading…</p>
  const done = STEPS.findIndex(s => s[0] === t.status)
  const dates = [t.placedAt, null, t.shippedAt, t.deliveredAt]
  const save = async e => {
    e.preventDefault()
    try { await api(`/api/orders/${id}/tracking`, { method: 'PUT', body: Object.fromEntries(new FormData(e.target)) }); notify('Courier details saved'); reload() }
    catch (x) { notify(x.message, true) }
  }
  return <div style={{ marginTop: 10 }}>
    {t.status === 'CANCELLED' ? <p>This order was cancelled.</p>
      : <ol className="tracking-steps" style={{ display: 'grid', listStyle: 'none', padding: 0, margin: 0, textAlign: 'center', fontSize: 13 }}>
        {STEPS.map(([key, label], i) => <li key={key} aria-current={i === done ? 'step' : undefined}
          style={{ borderTop: `4px solid ${i <= done ? '#0f766e' : '#cbd5e1'}`, paddingTop: 6, opacity: i <= done ? 1 : 0.55 }}>
          <b>{i <= done ? '✓ ' : ''}{label}</b><br />{i <= done && day(dates[i])}</li>)}
      </ol>}
    {t.trackingUrl && <p>{t.courierName}: <a href={t.trackingUrl} target="_blank" rel="noreferrer"><b>Track shipment</b></a></p>}
    {t.status !== 'CANCELLED' && <LiveTracking id={id} seller={seller} />}
    {seller && t.status !== 'CANCELLED' && <form className="row" onSubmit={save}>
      <input name="courierName" placeholder="Courier name" defaultValue={t.courierName || ''} required maxLength={60} />
      <input name="trackingUrl" type="url" placeholder="Tracking link (https://)" defaultValue={t.trackingUrl || ''} required maxLength={500} />
      <button className="btn s">Save</button>
    </form>}
  </div>
}

export default function Tracking({ o, seller }) {
  const [open, setOpen] = useState(false)
  return <div style={{ marginTop: 10 }}>
    <button type="button" className="btn s o" aria-expanded={open} onClick={() => setOpen(!open)}>{open ? 'Hide tracking' : 'Track order'}</button>
    {open && <Details id={o.id} status={o.status} seller={seller} />}
  </div>
}
