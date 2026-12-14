import { api, list, useLoad } from '../api'
import { useApp } from '../AppContext'

export default function AccessControl() {
  const { notify } = useApp()
  const { data, error, reload } = useLoad(() => api('/api/admin/access'), [])
  const run = async url => {
    try { await api('/api/admin/access/' + url, { method: 'PATCH' }); notify('Updated'); reload() }
    catch (x) { notify(x.message, true) }
  }
  const stores = [...list(data?.stores)].sort((a, b) => a.approved - b.approved)
  return <>
    {error && <p>{error}</p>}
    <h2 className="h" style={{ marginTop: 28 }}>Seller approval</h2>
    <div className="tw card"><table><tbody>{stores.map(s => <tr key={s.id}>
      <td><b>{s.name}</b><br />{s.owner}</td><td>{s.approved ? 'Approved' : 'Waiting'}</td>
      <td><button className={'btn s' + (s.approved ? ' d' : '')} onClick={() => run(`stores/${s.id}?approved=${!s.approved}`)}>{s.approved ? 'Suspend' : 'Approve'}</button></td>
    </tr>)}</tbody></table></div>
    <h2 className="h" style={{ marginTop: 28 }}>Block users</h2>
    <div className="tw card"><table><tbody>{list(data?.users).filter(u => u.role !== 'ADMIN').map(u => <tr key={u.id}>
      <td>{u.email}</td><td>{u.role}</td>
      <td><button className={'btn s' + (u.blocked ? '' : ' d')} onClick={() => confirm((u.blocked ? 'Unblock ' : 'Block ') + u.email + '?') && run(`users/${u.id}?blocked=${!u.blocked}`)}>{u.blocked ? 'Unblock' : 'Block'}</button></td>
    </tr>)}</tbody></table></div>
  </>
}
