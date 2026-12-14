import '../pages/Product.css'
import { useState } from 'react'
import { api, inr, list } from '../api'
import { useApp } from '../AppContext'
import { payOrder } from '../razorpay'
import Tracking from './Tracking'
import Returns from './Returns'
import PrintDocs from './PrintDocs'

// Rules enforced by the backend: unpaid -> CANCEL only; paid -> PENDING > CONFIRMED > SHIPPED > DELIVERED (cannot cancel after SHIPPED)
const PAID_NEXT = { PENDING: ['CONFIRMED', 'CANCELLED'], CONFIRMED: ['SHIPPED', 'CANCELLED'], SHIPPED: ['DELIVERED'] }
const nextStatuses = o => (o.paymentStatus === 'PAID' || o.paymentMethod === 'COD') ? (PAID_NEXT[o.status] || []) : (['PENDING', 'CONFIRMED', 'SHIPPED'].includes(o.status) ? ['CANCELLED'] : [])

const REASONS = ['Ordered by mistake', 'Found a better price', 'Delivery is taking too long', 'Wrong address', 'Other']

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
  const [asking, setAsking] = useState(false)
  const [reason, setReason] = useState(REASONS[0])
  const cancel = async () => {
    if (busy) return
    setBusy(true)
    try {
      await api(`/api/orders/${o.id}/cancel`, { method: 'POST', body: { reason } })
      notify(o.paymentStatus === 'PAID' ? 'Order cancelled. Refund started.' : 'Order cancelled')
      setAsking(false); done()
    } catch (x) { notify(x.message, true); done() }
    finally { setBusy(false) }
  }
  const canCancel = !admin && ['PENDING', 'CONFIRMED'].includes(o.status)
  const refundText = {
    PENDING: `Refund of ${inr(o.total)} started. It usually takes 5-7 working days.`,
    PROCESSED: `Refund of ${inr(o.total)} processed. It can take 5-7 working days to show in your account.`,
    FAILED: `Refund of ${inr(o.total)} is delayed. Our team will follow up.`
  }[o.refundStatus]
  const items = list(o.items || [])
  const cod = o.paymentMethod === 'COD'
  const unpaid = !cod && o.paymentStatus === 'UNPAID' && o.status !== 'CANCELLED'
  const payLabel = o.refundStatus ? { PENDING: 'REFUND PENDING', PROCESSED: 'REFUNDED', FAILED: 'REFUND FAILED' }[o.refundStatus] : cod && o.paymentStatus === 'UNPAID' ? 'CASH ON DELIVERY' : o.paymentStatus
  const next = nextStatuses(o)
  return <div className="card" style={{ marginBottom: 14 }}>
    <div className="row" style={{ alignItems: 'center' }}>
      <b>Order #{o.id}</b><span><span className={'badge ' + o.status}>{o.status}</span></span><b>{inr(o.total)}</b>
      {admin ? <span>
        <select value={o.status} disabled={!next.length} title={!cod && o.paymentStatus === 'UNPAID' ? 'Unpaid order: only cancellation is allowed' : ''}
          onChange={run(e => api(`/api/orders/${o.id}/status`, { method: 'PATCH', body: { status: e.target.value } }),
            'Order updated')}>
          {[o.status, ...next].map(s => <option key={s}>{s}</option>)}</select>
        {' '}<small>{payLabel}</small></span>
        : unpaid ? <button className="btn s y" disabled={busy} onClick={pay}>{busy ? 'Opening…' : 'Pay now'}</button> : <span>{payLabel}</span>}
    </div>
    <p style={{ margin: '8px 0 0', color: 'var(--mut)', fontSize: 14 }}>{items.map(i => <span key={i.productId} style={{ display: 'block', marginBottom: 6 }}>{i.imageUrl && <img className="thumb" src={i.imageUrl} alt="" />}{i.title} × {i.quantity}</span>)}{o.shippingAddress && <>Ship to: {o.shippingAddress}</>}</p>
    {(o.shipping > 0 || o.discount > 0) && <p style={{ margin: '8px 0 0', fontSize: 14, color: 'var(--mut)' }}>
      {o.shipping > 0 && <>Shipping: {inr(o.shipping)} </>}{o.discount > 0 && <>Coupon {o.couponCode}: −{inr(o.discount)}</>}</p>}
    <Tracking o={o} seller={admin} />
    <PrintDocs o={o} seller={admin} />
    {o.status === 'DELIVERED' && <Returns orderId={o.id} seller={admin} />}
    {o.cancelReason && <p style={{ margin: '8px 0 0', fontSize: 14, color: 'var(--mut)' }}>{o.cancelReason}</p>}
    {refundText && <p role="status" style={{ margin: '8px 0 0', fontSize: 14, fontWeight: 700 }}>{refundText}</p>}
    {canCancel && (asking
      ? <div style={{ display: 'flex', flexWrap: 'wrap', gap: 8, marginTop: 12, alignItems: 'center' }}>
        <select value={reason} onChange={e => setReason(e.target.value)} aria-label="Cancellation reason" style={{ maxWidth: 260 }}>
          {REASONS.map(r => <option key={r}>{r}</option>)}</select>
        <button className="btn s d" disabled={busy} onClick={cancel}>{busy ? 'Cancelling…' : 'Confirm cancel'}</button>
        <button className="btn s o" disabled={busy} onClick={() => setAsking(false)}>Keep order</button>
      </div>
      : <button className="btn s o" style={{ marginTop: 12 }} onClick={() => setAsking(true)}>Cancel order</button>)}
  </div>
}