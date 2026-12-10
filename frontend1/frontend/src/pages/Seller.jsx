import { useState } from 'react'
import { Routes, Route, NavLink, Link } from 'react-router-dom'
import { api, list, inr, useLoad } from '../api'
import { useApp } from '../AppContext'
import OrderCard from '../components/OrderCard'
import { categories } from '../categories'

const Picker = ({ stores, slug, set }) => <div style={{ maxWidth: 260, marginBottom: 14 }}><select value={slug} onChange={e => set(e.target.value)} aria-label="Store">{stores.map(s => <option key={s.slug} value={s.slug}>{s.name}</option>)}</select></div>

function Actions({ p, run }) {
  const edit = () => {
    const price = prompt('Price (₹)', p.price); if (price === null) return
    const stock = prompt('Stock', p.stock); if (stock === null) return
    run(() => api('/api/products/' + p.id, { method: 'PATCH', body: { price: +price, stock: +stock } }), 'Product updated')
  }
  const hide = () => confirm('Hide this product from the store?') && run(() => api('/api/products/' + p.id, { method: 'DELETE' }), 'Product hidden')
  return <><button className="btn s o" onClick={edit}>Edit</button>{' '}<button className="btn s d" onClick={hide}>Hide</button></>
}

function Stores({ stores, reload }) {
  const { notify } = useApp()
  const create = async e => {
    e.preventDefault(); const f = e.target
    try { await api('/api/stores', { method: 'POST', body: { name: new FormData(f).get('name') } }); notify('Store created'); f.reset(); reload() }
    catch (x) { notify(x.message, true) }
  }
  return <><h2 className="h">My stores</h2>
    <form className="card row" style={{ marginBottom: 16 }} onSubmit={create}>
      <div><label>Store name</label><input name="name" required minLength={2} /></div><button className="btn" style={{ flex: '0 0 auto' }}>Create store</button></form>
    <div className="grid">{stores.map(s => <div className="card" key={s.slug}><h3>{s.name}</h3><p style={{ color: 'var(--mut)' }}>/{s.slug}</p><Link className="btn s o" to={'/store/' + s.slug}>View storefront</Link></div>)}
      {!stores.length && <div className="empty card">No stores yet. Create your first one above.</div>}</div></>
}

function Products({ stores, slug, set }) {
  const { notify } = useApp(), { data, loading, reload } = useLoad(() => slug ? api(`/api/stores/${slug}/products?limit=100`) : Promise.resolve([]), [slug]), ps = list(data)
  const run = async (fn, msg) => { try { await fn(); notify(msg); reload() } catch (e) { notify(e.message, true) } }
  const add = e => {
    e.preventDefault()
    const f = e.target, d = Object.fromEntries(new FormData(f))
    d.price = +d.price; d.stock = +d.stock
    if (!d.imageUrl) delete d.imageUrl
    run(async () => { await api(`/api/stores/${slug}/products`, { method: 'POST', body: d }); f.reset() }, 'Product added')
  }
  if (!stores.length) return <div className="empty card">Create a store first.</div>
  return <><h2 className="h">Products</h2><Picker stores={stores} slug={slug} set={set} />
    <form className="card" style={{ marginBottom: 16 }} onSubmit={add}>
      <div className="row"><div><label>Title</label><input name="title" required /></div><div><label>Price (₹)</label><input name="price" type="number" step="0.01" min="0" required /></div><div><label>Stock</label><input name="stock" type="number" min="0" required /></div></div>
      <div className="row"><div><label>Category</label><select name="category"><option value="">Auto (title se)</option>{categories.map(c => <option key={c.name}>{c.name}</option>)}</select></div></div>
      <div className="row"><div><label>Description</label><input name="description" /></div><div><label>Image URL</label><input name="imageUrl" type="url" /></div><button className="btn" style={{ flex: '0 0 auto' }}>Add product</button></div>
      <p style={{ color: 'var(--mut)', fontSize: 14 }}>Har sale par 10% platform fee kategi.</p></form>
    <div className="tw card"><table><thead><tr><th>Title</th><th>Price</th><th>Stock</th><th /></tr></thead><tbody>
      {loading ? <tr><td colSpan="4" className="empty">Loading…</td></tr> : ps.map(p => <tr key={p.id}><td>{p.title}</td><td>{inr(p.price)}</td><td>{p.stock}</td><td><Actions p={p} run={run} /></td></tr>)}
      {!loading && !ps.length && <tr><td colSpan="4" className="empty">No products yet.</td></tr>}</tbody></table></div></>
}

function Orders({ stores, slug, set }) {
  const { data, loading, reload } = useLoad(() => slug ? api('/api/orders/store/' + slug) : Promise.resolve([]), [slug]), o = list(data)
  if (!stores.length) return <div className="empty card">Create a store first.</div>
  return <><h2 className="h">Store orders</h2><Picker stores={stores} slug={slug} set={set} />{loading ? <div className="empty">Loading…</div> : o.length ? o.map(x => <OrderCard key={x.id} o={x} admin done={reload} />) : <div className="empty card">No orders yet.</div>}</>
}

function Overview({ stores }) {
  const { notify } = useApp()
  const { data, loading, reload } = useLoad(() => Promise.all(stores.map(async s => ({ s, p: list(await api(`/api/stores/${s.slug}/products?limit=100`)), o: list(await api('/api/orders/store/' + s.slug)) }))), [stores.map(x => x.slug).join()])
  const run = async (fn, msg) => { try { await fn(); notify(msg); reload() } catch (e) { notify(e.message, true) } }
  if (!stores.length) return <><h2 className="h">Welcome, seller 👋</h2><div className="empty card">Create your first store under <b>Stores</b> to start selling.</div></>
  if (loading || !data) return <div className="empty">Loading…</div>
  const prods = data.flatMap(x => x.p.map(p => ({ ...p, sn: x.s.name }))), ords = data.flatMap(x => x.o)
  const sales = ords.filter(x => x.paymentStatus === 'PAID' && x.status !== 'CANCELLED')
  const rev = sales.reduce((t, x) => t + Number(x.total), 0)
  const fee = sales.reduce((t, x) => t + Number(x.commission || 0), 0)
  const k = [['Stores', stores.length], ['Products', prods.length], ['Orders', ords.length], ['Paid sales', inr(rev)], ['Admin fee (10%)', inr(fee)], ['Aapki kamai', inr(rev - fee)]]
  return <><h2 className="h">Seller overview</h2><div className="grid">{k.map(([l, v]) => <div className="card kpi" key={l}><span>{l}</span><b>{v}</b></div>)}</div>
    <div className="bar" style={{ margin: '28px 0 12px' }}><h2 className="h" style={{ margin: 0 }}>My products</h2><Link className="btn s" to="/seller/products">+ Add product</Link></div>
    <div className="tw card"><table><thead><tr><th>Title</th><th>Store</th><th>Price</th><th>Stock</th><th /></tr></thead><tbody>
      {prods.map(p => <tr key={p.id}><td>{p.title}</td><td>{p.sn}</td><td>{inr(p.price)}</td><td>{p.stock}</td><td style={{ whiteSpace: 'nowrap' }}><Actions p={p} run={run} /></td></tr>)}
      {!prods.length && <tr><td colSpan="5" className="empty">No products yet. Press “+ Add product”.</td></tr>}</tbody></table></div>
    <h2 className="h" style={{ margin: '28px 0 12px' }}>Orders</h2>{ords.length ? ords.map(x => <OrderCard key={x.id} o={x} admin done={reload} />) : <div className="empty card">No orders yet.</div>}</>
}

export default function Seller() {
  const { data, loading, reload } = useLoad(() => api('/api/stores/mine'), []), stores = list(data), [sel, set] = useState('')
  const slug = sel || stores[0]?.slug || ''
  return <div className="wrap dash"><aside className="side"><NavLink to="/seller" end>Overview</NavLink><NavLink to="/seller/stores">Stores</NavLink><NavLink to="/seller/products">Products</NavLink><NavLink to="/seller/orders">Orders</NavLink></aside>
    <div>{loading ? <div className="empty">Loading…</div> : <Routes><Route index element={<Overview stores={stores} />} /><Route path="stores" element={<Stores stores={stores} reload={reload} />} /><Route path="products" element={<Products stores={stores} slug={slug} set={set} />} /><Route path="orders" element={<Orders stores={stores} slug={slug} set={set} />} /></Routes>}</div></div>
}