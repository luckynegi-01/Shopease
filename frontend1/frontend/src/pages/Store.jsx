import { useState } from 'react'
import { useParams, useNavigate, Link } from 'react-router-dom'
import { api, list, useLoad } from '../api'
import { useApp } from '../AppContext'
import ProductCard from '../components/ProductCard'
import { StoreHeader } from '../components/StoreProfile'
import { Reveal } from '../components/Fx'
function useAdd() {
  const nav = useNavigate(), { user, role, notify, refreshCart } = useApp()
  return async id => {
    if (!user) return nav('/login')
    if (role !== 'customer') return notify('Only customer accounts can shop. Log out to switch role.', true)
    try { await api('/api/cart', { method: 'POST', body: { productId: id, quantity: 1 } }); notify('Added to cart'); refreshCart() } catch (e) { notify(e.message, true) }
  }
}
export async function loadAll(q = '') {
  const qs = encodeURIComponent(q)
  try { return list(await api(`/api/products?q=${qs}&limit=300`)) }
  catch {
    const st = list(await api('/api/stores'))
    const all = await Promise.all(st.map(s => api(`/api/stores/${s.slug}/products?q=${qs}&limit=100`).then(r => list(r).map(p => ({ ...p, storeName: p.storeName || s.name, storeSlug: p.storeSlug || s.slug }))).catch(() => [])))
    return all.flat()
  }
}
/* every product from every seller, grouped store by store, visible without searching */
export function AllShop() {
  const [q, setQ] = useState(''), [term, setTerm] = useState(''), add = useAdd()
  const { data, loading, error } = useLoad(() => loadAll(term), [term])
  const groups = {}; (data || []).forEach(p => { const k = p.storeSlug || p.store?.slug || p.storeName || p.store?.name || 'store'; (groups[k] ||= { name: p.storeName || p.store?.name || k, slug: p.storeSlug || p.store?.slug, items: [] }).items.push(p) })
  return <>
    <form className="bar" onSubmit={e => { e.preventDefault(); setTerm(q) }}><input value={q} onChange={e => setQ(e.target.value)} placeholder="Search products (optional)" aria-label="Search" /><button className="btn s">Search</button>{term && <button type="button" className="btn s o" onClick={() => { setQ(''); setTerm('') }}>Show all</button>}</form>
    {loading ? <div className="empty">Loading products…</div> : error ? <div className="card empty">{error}<br /><small>The shop needs GET /api/products (or GET /api/stores) on the backend. See BACKEND_ADMIN.md.</small></div>
      : !data.length ? <div className="empty card">No products yet.</div>
      : Object.values(groups).map(g => <Reveal key={g.name} style={{ marginBottom: 30 }}>
        <h3 style={{ marginBottom: 12 }}>{g.slug ? <Link to={'/store/' + g.slug}>{g.name}</Link> : g.name} <span style={{ color: 'var(--mut)', fontSize: 14, fontWeight: 400 }}>{g.items.length} items</span></h3>
        <div className="grid">{g.items.map(p => <ProductCard key={p.id} p={p} onAdd={add} />)}</div></Reveal>)}
  </>
}
export default function Store() {
  const { slug } = useParams(), add = useAdd(), [q, setQ] = useState(''), [term, setTerm] = useState('')
  const { data, loading, error } = useLoad(() => slug ? Promise.all([api('/api/stores/' + slug), api(`/api/stores/${slug}/products?q=${encodeURIComponent(term)}&limit=100`)]) : Promise.resolve(null), [slug, term])
  if (!slug) return <div className="wrap sec"><h2>All products</h2><p className="sub">Products from every store, in one place.</p><AllShop /></div>
  if (loading) return <div className="wrap sec empty">Loading…</div>
  if (error) return <div className="wrap sec empty">{error}</div>
  const [s, pr] = data, ps = list(pr)
  return <div className="wrap sec"><StoreHeader slug={slug} /><h2>{s.name || slug}</h2><p className="sub">{s.description || 'All products from this store.'}</p>
    <form className="bar" onSubmit={e => { e.preventDefault(); setTerm(q) }}><input value={q} onChange={e => setQ(e.target.value)} placeholder="Search in this store (optional)" aria-label="Search" /><button className="btn s">Search</button></form>
    <div className="grid">{ps.map(p => <ProductCard key={p.id} p={p} onAdd={add} />)}{!ps.length && <div className="empty">No products found.</div>}</div></div>
}
