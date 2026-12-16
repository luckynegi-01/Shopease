import { api, list, useLoad } from '../api'
import { useApp } from '../AppContext'
import AccessControl from '../components/AccessControl'
import Reports from '../components/Reports'
import AuditTrail from '../components/AuditTrail'
import FraudList from '../components/FraudList'
import { AdminPayouts } from '../components/Payouts'

export default function AdminContent({ only }) {
  const show = k => !only || only === k
  const { notify } = useApp()
  const cats = useLoad(() => api('/api/categories'), []), bans = useLoad(() => api('/api/banners'), []), coupons = useLoad(() => api('/api/coupons'), []), zones = useLoad(() => api('/api/delivery-zones'), [])
  const run = async (fn, msg, src) => {
    try { await fn(); notify(msg); src.reload(); return true } catch (e) { notify(e.message, true); return false }
  }
  const add = (url, msg, src) => async e => {
    e.preventDefault(); const f = e.target
    if (await run(() => api(url, { method: 'POST', body: Object.fromEntries([...new FormData(f)].filter(([, v]) => v !== '')) }), msg, src)) f.reset()
  }
  const addCoupon = async e => {
    e.preventDefault()
    const form = e.target, values = Object.fromEntries(new FormData(form))
    const percent = Number(values.percent || 0), flat = Number(values.flat || 0)
    if ((percent > 0) === (flat > 0)) {
      notify('Enter either a percent or a flat discount, not both', true)
      return
    }
    if (await run(() => api('/api/coupons', {
      method: 'POST',
      body: Object.fromEntries(Object.entries(values).filter(([, v]) => v !== ''))
    }), 'Coupon added', coupons)) form.reset()
  }
  const remove = (url, src) => confirm('Delete this item?') && run(() => api(url, { method: 'DELETE' }), 'Deleted', src)
  return <>
    {show('catalog') && <>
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

    </>}

    {show('coupons') && <>
    <h2 className="h" style={{ marginTop: 28 }}>Coupons</h2>
    {coupons.error && <p>{coupons.error}</p>}
    <form className="card row" onSubmit={addCoupon}>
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

    </>}

    {show('delivery') && <>
    <h2 className="h" style={{ marginTop: 28 }}>Delivery areas</h2>
    <p>No areas added means delivery everywhere. Once you add one, orders are accepted only for the listed areas.</p>
    {zones.error && <p>{zones.error}</p>}
    <form className="card row" onSubmit={add('/api/delivery-zones', 'Area saved', zones)}>
      <input name="prefix" placeholder="First 3 digits of PIN (462)" required pattern="[1-9][0-9]{2}" maxLength={3} />
      <input name="days" type="number" min="1" max="30" placeholder="Delivery days" required />
      <button className="btn">Save</button>
    </form>
    <div className="tw card"><table><tbody>{list(zones.data).map(z => <tr key={z.id}>
      <td>{z.prefix}xxx</td><td>{z.days} days</td>
      <td><button className="btn s d" onClick={() => remove('/api/delivery-zones/' + z.id, zones)}>Delete</button></td>
    </tr>)}</tbody></table></div>
    </>}
    {show('security') && <><AccessControl /><FraudList /></>}
    {show('reports') && <Reports />}
    {show('payouts') && <AdminPayouts />}
    {show('audit') && <AuditTrail />}
  </>
}