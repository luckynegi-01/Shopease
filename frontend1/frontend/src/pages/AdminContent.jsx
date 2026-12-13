import { api, list, useLoad } from '../api'
import { useApp } from '../AppContext'

export default function AdminContent() {
  const { notify } = useApp()
  const cats = useLoad(() => api('/api/categories'), []), bans = useLoad(() => api('/api/banners'), []), coupons = useLoad(() => api('/api/coupons'), [])
  const run = async (fn, msg, src) => {
    try { await fn(); notify(msg); src.reload(); return true } catch (e) { notify(e.message, true); return false }
  }
  const add = (url, msg, src) => async e => {
    e.preventDefault(); const f = e.target
    if (await run(() => api(url, { method: 'POST', body: Object.fromEntries([...new FormData(f)].filter(([, v]) => v !== '')) }), msg, src)) f.reset()
  }
  const remove = (url, src) => confirm('Delete this item?') && run(() => api(url, { method: 'DELETE' }), 'Deleted', src)
  return <>
    <h2 className="h">Categories</h2>
    {cats.error && <p>{cats.error}</p>}
    <form className="card row" onSubmit={add('/api/categories', 'Category added', cats)}>
      <input name="name" placeholder="Category name" required maxLength={100} />
      <input name="icon" placeholder="Icon (emoji)" maxLength={16} />
      <button className="btn">Add</button>
    </form>
    <div className="tw card"><table><tbody>{list(cats.data).map(c => <tr key={c.id}>
      <td>{c.icon} {c.name}</td>
      <td><button className="btn s d" onClick={() => remove('/api/categories/' + c.id, cats)}>Delete</button></td>
    </tr>)}</tbody></table></div>

    <h2 className="h" style={{ marginTop: 28 }}>Banners</h2>
    {bans.error && <p>{bans.error}</p>}
    <form className="card row" onSubmit={add('/api/banners', 'Banner added', bans)}>
      <input name="title" placeholder="Title" required maxLength={120} />
      <input name="imageUrl" type="url" placeholder="Image URL (https://)" required />
      <input name="linkUrl" placeholder="Link (/search?q=shoes)" />
      <button className="btn">Add</button>
    </form>
    <div className="tw card"><table><tbody>{list(bans.data).map(b => <tr key={b.id}>
      <td><img className="thumb" src={b.imageUrl} alt="" />{b.title}</td>
      <td>{b.active ? 'Visible' : 'Hidden'}</td>
      <td><button className="btn s o" onClick={() => run(() => api(`/api/banners/${b.id}/toggle`, { method: 'PATCH' }), 'Updated', bans)}>{b.active ? 'Hide' : 'Show'}</button>{' '}
        <button className="btn s d" onClick={() => remove('/api/banners/' + b.id, bans)}>Delete</button></td>
    </tr>)}</tbody></table></div>

    <h2 className="h" style={{ marginTop: 28 }}>Coupons</h2>
    {coupons.error && <p>{coupons.error}</p>}
    <form className="card row" onSubmit={add('/api/coupons', 'Coupon added', coupons)}>
      <input name="code" placeholder="Code (SAVE10)" required maxLength={30} />
      {[['percent', 'Percent off'], ['flat', 'or flat ₹ off'], ['minOrder', 'Minimum order ₹'], ['maxDiscount', 'Max discount ₹']]
        .map(([n, l]) => <input key={n} name={n} type="number" min="0" placeholder={l} />)}
      <input name="expiresOn" type="date" aria-label="Expiry date" />
      <button className="btn">Add</button>
    </form>
    <div className="tw card"><table><tbody>{list(coupons.data).map(c => <tr key={c.id}>
      <td><b>{c.code}</b></td>
      <td>{c.percent ? c.percent + '% off' : '₹' + c.flatPaise / 100 + ' off'}, min ₹{c.minPaise / 100}{c.expiresOn && ', till ' + c.expiresOn}</td>
      <td><button className="btn s o" onClick={() => run(() => api(`/api/coupons/${c.id}/toggle`, { method: 'PATCH' }), 'Updated', coupons)}>{c.active ? 'Disable' : 'Enable'}</button></td>
    </tr>)}</tbody></table></div>
  </>
}
