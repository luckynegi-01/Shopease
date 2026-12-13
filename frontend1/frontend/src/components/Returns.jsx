import { api, useLoad } from '../api'
import { useApp } from '../AppContext'

export default function Returns({ orderId, seller }) {
  const { notify } = useApp()
  const { data, reload } = useLoad(() => api(`/api/orders/${orderId}/return`), [orderId])
  const send = async (method, body, message) => {
    try { await api(`/api/orders/${orderId}/return`, { method, body }); notify(message); reload() }
    catch (x) { notify(x.message, true) }
  }
  const r = data?.request
  if (r) return <div role="status" style={{ marginTop: 10, fontSize: 14 }}>
    <b>{r.type}: {r.status}</b><br />{r.reason}{r.note && <><br />Seller: {r.note}</>}
    {seller && <div style={{ display: 'flex', gap: 8, marginTop: 8 }}>
      {r.status === 'REQUESTED' && <>
        <button className="btn s" onClick={() => send('PATCH', { status: 'APPROVED' }, 'Approved')}>Approve</button>
        <button className="btn s d" onClick={() => send('PATCH', { status: 'REJECTED' }, 'Rejected')}>Reject</button></>}
      {r.status === 'APPROVED' && <button className="btn s" onClick={() => confirm(r.type === 'RETURN' && !data.cod
        ? 'Item received? This will refund the customer.' : 'Mark as completed?') && send('PATCH', { status: 'COMPLETED' }, 'Completed')}>
        {r.type === 'RETURN' ? 'Item received' : 'Replacement sent'}</button>}
    </div>}
    {r.type === 'RETURN' && data.cod && r.status === 'COMPLETED' && <p>Cash order: the refund is sent manually by UPI or bank transfer.</p>}
  </div>
  if (seller || !data?.eligible) return null
  return <details style={{ marginTop: 10 }}><summary>Return or replace</summary>
    <form onSubmit={e => { e.preventDefault(); send('POST', Object.fromEntries(new FormData(e.target)), 'Request sent') }}>
      <select name="type" aria-label="Request type"><option value="RETURN">Return and refund</option><option value="REPLACEMENT">Replacement</option></select>
      <textarea name="reason" required minLength={10} maxLength={500} placeholder="What is the problem?" />
      <button className="btn s">Send request</button>
    </form>
  </details>
}
