import { api, list, useLoad } from '../api'

export default function AuditTrail() {
  const { data, error, reload } = useLoad(() => api('/api/admin/audit'), [])
  return <>
    <h2 className="h" style={{ marginTop: 28 }}>Audit log (last 200 changes)</h2>
    {error && <p>{error}</p>}
    <button type="button" className="btn s o" onClick={reload}>Refresh</button>
    <div className="tw card"><table>
      <thead><tr><th>When</th><th>Who</th><th>Action</th></tr></thead>
      <tbody>{list(data).map(a => <tr key={a.id}>
        <td>{new Date(a.createdAt).toLocaleString('en-IN')}</td>
        <td>{a.email}<br />{a.role}</td>
        <td>{a.method} {a.path}</td>
      </tr>)}</tbody>
    </table></div>
  </>
}
