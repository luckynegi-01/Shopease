import { api, list, useLoad } from '../api'
import { useApp } from '../AppContext'

export default function FraudList() {
  const { notify } = useApp()
  const { data, error, reload } = useLoad(() => api('/api/admin/fraud'), [])
  const toggle = async u => {
    if (!confirm((u.blocked ? 'Unblock ' : 'Block ') + u.email + '?')) return
    try { await api(`/api/admin/access/users/${u.userId}?blocked=${!u.blocked}`, { method: 'PATCH' }); notify('Updated'); reload() }
    catch (x) { notify(x.message, true) }
  }
  const rows = list(data)
  return <>
    <h2 className="h" style={{ marginTop: 28 }}>Fraud checks (last 30 days)</h2>
    <p>Customers with 3 or more own cancellations, or 5 or more failed payments.</p>
    {error && <p>{error}</p>}
    {!error && !rows.length && <div className="empty card">No flagged customers.</div>}
    {rows.length > 0 && <div className="tw card"><table><tbody>{rows.map(u => <tr key={u.userId}>
      <td>{u.email}</td><td>{u.cancelled} cancelled</td><td>{u.failedPayments} failed payments</td>
      <td><button className={'btn s' + (u.blocked ? '' : ' d')} onClick={() => toggle(u)}>{u.blocked ? 'Unblock' : 'Block'}</button></td>
    </tr>)}</tbody></table></div>}
  </>
}
