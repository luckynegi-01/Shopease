import { api, inr, list } from '../api'
import { useApp } from '../AppContext'
export default function OrderCard({ o, admin, done }) {
  const { notify } = useApp()
  const run = (fn, msg) => async e => { try { await fn(e); notify(msg); done() } catch (x) { notify(x.message, true) } }
  const items = list(o.items || [])
  const unpaid = o.paymentStatus === 'UNPAID' && o.status !== 'CANCELLED'
  return <div className="card" style={{ marginBottom: 14 }}>
    <div className="row" style={{ alignItems: 'center' }}>
      <b>Order #{o.id}</b><span><span className={'badge ' + o.status}>{o.status}</span></span><b>{inr(o.total ?? o.totalAmount)}</b>
      {admin ? <select value={o.status} onChange={run(e => api(`/api/orders/${o.id}/status`, { method: 'PATCH', body: { status: e.target.value } }), 'Order updated')}>
        {['PENDING', 'CONFIRMED', 'SHIPPED', 'DELIVERED', 'CANCELLED'].map(s => <option key={s}>{s}</option>)}</select>
        : unpaid ? <button className="btn s y" onClick={run(() => api(`/api/orders/${o.id}/pay`, { method: 'POST' }), 'Payment successful')}>Pay now</button> : <span />}
    </div>
    <p style={{ margin: '8px 0 0', color: 'var(--mut)', fontSize: 14 }}>{items.map(i => `${i.title || i.productTitle} × ${i.quantity ?? i.qty}`).join(', ')}{o.shippingAddress && <><br />Ship to: {o.shippingAddress}</>}</p>
  </div>
}
