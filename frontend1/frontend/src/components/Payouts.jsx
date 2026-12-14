import { useState } from 'react'
import { api, inr, list, useLoad } from '../api'
import { useApp } from '../AppContext'

const LABEL = { WAITING: 'Waiting', ON_HOLD: 'On hold (return request)', READY: 'Ready to pay', PAID: 'Paid' }
const day = d => d ? new Date(d).toLocaleDateString('en-IN') : ''

export default function Payouts({ stores, admin }) {
  const { notify } = useApp()
  const [sel, setSel] = useState('')
  const id = sel || stores[0]?.id
  const { data: d, error, reload } = useLoad(() => id ? api('/api/payouts/' + id) : Promise.resolve(null), [id])
  const pay = async e => {
    e.preventDefault()
    const reference = new FormData(e.target).get('reference')
    if (!confirm(`Confirm that ${inr(d.ready)} has been sent to this seller?`)) return
    try { await api('/api/payouts/' + id, { method: 'POST', body: { reference, expected: d.ready } }); notify('Marked as paid'); reload() }
    catch (x) { notify(x.message, true); reload() }
  }
  return <>
    <h2 className="h" style={{ marginTop: 28 }}>Payouts</h2>
    <select value={id || ''} onChange={e => setSel(e.target.value)} aria-label="Store">{stores.map(s => <option key={s.id} value={s.id}>{s.name}</option>)}</select>
    {error && <p>{error}</p>}
    {d?.rows && <>
      <div className="card"><p>Ready to pay: <b>{inr(d.ready)}</b></p><p>Waiting or on hold: <b>{inr(d.waiting)}</b></p>
        <p>Already paid: <b>{inr(d.paid)}</b></p><p>Commission deducted: <b>{inr(d.commission)}</b></p></div>
      {admin && d.ready > 0 && <form className="card row" onSubmit={pay}>
        <input name="reference" required maxLength={80} placeholder="Bank transfer reference (UTR)" />
        <button className="btn">Mark {inr(d.ready)} as paid</button></form>}
      <div className="tw card"><table>
        <thead><tr><th>Order</th><th>Total</th><th>Commission</th><th>Payout</th><th>Status</th></tr></thead>
        <tbody>{d.rows.map(r => <tr key={r.orderId}><td>#{r.orderId}</td><td>{inr(r.total)}</td><td>{inr(r.commission)}</td><td>{inr(r.amount)}</td>
          <td>{LABEL[r.state]}{r.state === 'WAITING' && r.date && `, ready on ${day(r.date)}`}
            {r.state === 'PAID' && `, ${day(r.date)} (${r.reference})`}</td></tr>)}</tbody>
      </table></div>
    </>}
  </>
}

export function AdminPayouts() {
  const { data } = useLoad(() => api('/api/admin/access'), [])
  return <Payouts stores={list(data?.stores)} admin />
}
