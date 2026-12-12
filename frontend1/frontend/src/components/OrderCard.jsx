import '../pages/Product.css'
import { useState } from 'react'
import { api, inr, list } from '../api'
import { useApp } from '../AppContext'
import { payOrder } from '../razorpay'

// Rules enforced by the backend: unpaid -> CANCEL only; paid -> PENDING > CONFIRMED > SHIPPED > DELIVERED (cannot cancel after SHIPPED)
const PAID_NEXT = { PENDING: ['CONFIRMED', 'CANCELLED'], CONFIRMED: ['SHIPPED', 'CANCELLED'], SHIPPED: ['DELIVERED'] }
const nextStatuses = o => o.paymentStatus === 'PAID' ? (PAID_NEXT[o.status] || []) : (['PENDING', 'CONFIRMED', 'SHIPPED'].includes(o.status) ? ['CANCELLED'] : [])

export default function OrderCard({ o, admin, done }) {
  const { notify, user } = useApp()
  const [busy, setBusy] = useState(false)
  const run = (fn, msg) => async e => { try { await fn(e); notify(msg); done() } catch (x) { notify(x.message, true) } }
  const pay = async () => {
    if (busy) return
    setBusy(true)
    try { await payOrder(o.id, user); notify('Payment successful!'); done() }
    catch (x) { notify(x.message, true); done() }
    finally { setBusy(false) }
  }
  const items = list(o.items || [])
  const unpaid = o.paymentStatus === 'UNPAID' && o.status !== 'CANCELLED'
  const payLabel = o.status === 'CANCELLED' && o.paymentStatus === 'PAID' ? 'REFUNDED' : o.paymentStatus
  const next = nextStatuses(o)
  return <div className="card" style={{ marginBottom: 14 }}>
    <div className="row" style={{ alignItems: 'center' }}>
      <b>Order #{o.id}</b><span><span className={'badge ' + o.status}>{o.status}</span></span><b>{inr(o.total)}</b>
      {admin ? <span>
        <select value={o.status} disabled={!next.length} title={o.paymentStatus === 'UNPAID' ? 'Unpaid order: only cancellation is allowed' : ''}
          onChange={run(e => api(`/api/orders/${o.id}/status`, { method: 'PATCH', body: { status: e.target.value } }),
            'Order updated')}>
          {[o.status, ...next].map(s => <option key={s}>{s}</option>)}</select>
        {' '}<small>{payLabel}</small></span>
        : unpaid ? <button className="btn s y" disabled={busy} onClick={pay}>{busy ? 'Opening…' : 'Pay now'}</button> : <span>{payLabel}</span>}
    </div>
    <p style={{ margin: '8px 0 0', color: 'var(--mut)', fontSize: 14 }}>{items.map(i => <span key={i.productId} style={{ display: 'block', marginBottom: 6 }}>{i.imageUrl && <img className="thumb" src={i.imageUrl} alt="" />}{i.title} × {i.quantity}</span>)}{o.shippingAddress && <>Ship to: {o.shippingAddress}</>}</p>
  </div>
}