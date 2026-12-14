import { useState } from 'react'
import { api, inr, list, useLoad } from '../api'

export default function Analytics({ stores }) {
  const [sel, setSel] = useState(''), [days, setDays] = useState(30)
  const slug = sel || stores[0]?.slug
  const { data: d, error } = useLoad(() => slug ? api(`/api/stores/${slug}/analytics?days=${days}`) : Promise.resolve(null), [slug, days])
  const max = Math.max(1, ...list(d?.daily).map(x => x.sales))
  return <>
    <h2 className="h">Sales analytics</h2>
    <div className="row">
      <select value={slug || ''} onChange={e => setSel(e.target.value)} aria-label="Store">{stores.map(s => <option key={s.slug} value={s.slug}>{s.name}</option>)}</select>
      <select value={days} onChange={e => setDays(+e.target.value)} aria-label="Period"><option value={7}>Last 7 days</option><option value={30}>Last 30 days</option><option value={90}>Last 90 days</option></select>
    </div>
    {error && <p>{error}</p>}
    {d?.daily && <>
      <div className="card"><p>Sales: <b>{inr(d.sales)}</b></p><p>Orders: <b>{d.orders}</b></p>
        <p>Customers: <b>{d.customers}</b>, repeat customers: <b>{d.repeatCustomers}</b></p></div>
      <h3>Daily sales</h3>
      <div className="card" role="img" aria-label="Daily sales chart" style={{ display: 'flex', alignItems: 'flex-end', gap: 2, height: 160 }}>
        {d.daily.map(x => <div key={x.date} title={`${x.date}: ${inr(x.sales)}, ${x.orders} orders`}
          style={{ flex: 1, height: `${x.sales / max * 100}%`, minHeight: 2, background: '#0f766e' }} />)}
      </div>
      <h3>Best sellers</h3>
      {d.bestSellers.length ? <div className="tw card"><table><tbody>{d.bestSellers.map(p => <tr key={p.title}>
        <td>{p.title}</td><td>{p.quantity} sold</td><td>{inr(p.sales)}</td></tr>)}</tbody></table></div>
        : <div className="empty card">No sales in this period.</div>}
    </>}
  </>
}
