import { useState } from 'react'
import { api, inr, list } from '../api'
import { useApp } from '../AppContext'

export default function OrderCard({ o, admin, done }) {
  const { notify } = useApp()
  const [open, setOpen] = useState(false)
  const run = (fn, msg) => async e => { try { await fn(e); notify(msg); done() } catch (x) { notify(x.message, true) } }
  const pay = run(async () => { await api(`/api/orders/${o.id}/demo-pay`, { method: 'POST' }); setOpen(false) }, 'Payment successful (demo)')
  const items = list(o.items || [])
  const unpaid = o.paymentStatus === 'UNPAID' && o.status !== 'CANCELLED'
  return <div className="card" style={{ marginBottom: 14 }}>
    <div className="row" style={{ alignItems: 'center' }}>
      <b>Order #{o.id}</b><span><span className={'badge ' + o.status}>{o.status}</span></span><b>{inr(o.total)}</b>
      {admin ? <select value={o.status} onChange={run(e => api(`/api/orders/${o.id}/status`, { method: 'PATCH', body: { status: e.target.value } }), 'Order updated')}>
        {['PENDING', 'CONFIRMED', 'SHIPPED', 'DELIVERED', 'CANCELLED'].map(s => <option key={s}>{s}</option>)}</select>
        : unpaid ? <button className="btn s y" onClick={() => setOpen(!open)}>Pay now</button> : <span>{o.paymentStatus}</span>}
    </div>
    {open && unpaid && !admin && <div style={{ marginTop: 12 }}>
      <p><b>Demo Netbanking</b> (asli paisa nahi katega). Bank chuno:</p>
      {['SBI', 'HDFC', 'ICICI', 'Axis'].map(bank => <button key={bank} className="btn s o" style={{ marginRight: 8 }} onClick={() => confirm(`${bank}: ${inr(o.total)} ka demo payment Success karein?`) && pay()}>{bank}</button>)}
    </div>}
    <p style={{ margin: '8px 0 0', color: 'var(--mut)', fontSize: 14 }}>{items.map(i => `${i.title} × ${i.quantity}`).join(', ')}{o.shippingAddress && <><br />Ship to: {o.shippingAddress}</>}</p>
  </div>
}