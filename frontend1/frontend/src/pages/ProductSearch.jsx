import { useEffect, useState } from 'react'
import { useSearchParams } from 'react-router-dom'
import { api } from '../api'
import { useApp } from '../AppContext'
import { categories } from '../categories'
import ProductCard from '../components/ProductCard'

export default function ProductSearch() {
  const [params, setParams] = useSearchParams()
  const { role, notify, refreshCart } = useApp()
  const [state, setState] = useState({ loading: true })
  const [retry, setRetry] = useState(0)
  const query = params.toString()
  const page = Number(params.get('page')) || 1

  useEffect(() => {
    let stale = false // purana response naye ke upar na aaye
    setState({ loading: true })
    api('/api/products/search?' + query)
      .then(data => !stale && setState({ data }))
      .catch(e => !stale && setState({ error: e.message }))
    return () => { stale = true }
  }, [query, retry])

  const apply = e => {
    e.preventDefault()
    const next = new URLSearchParams()
    new FormData(e.target).forEach((v, k) => v.trim() && next.set(k, v.trim()))
    setParams(next)
  }
  const go = n => { const next = new URLSearchParams(params); next.set('page', n); setParams(next); window.scrollTo(0, 0) }
  const add = async id => {
    if (role !== 'customer') return notify('Please sign in as a customer to add items', true)
    try { await api('/api/cart', { method: 'POST', body: { productId: id, quantity: 1 } }); notify('Added to cart'); refreshCart() }
    catch (x) { notify(x.message, true) }
  }
  const { data, loading, error } = state
  const get = k => params.get(k) || ''

  return <div className="wrap" style={{ paddingTop: 24, paddingBottom: 40 }}>
    <h2 className="h">Search products</h2>
    <form key={query} className="card" onSubmit={apply} style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit,minmax(150px,1fr))', gap: 10, marginBottom: 18 }}>
      <input name="q" defaultValue={get('q')} placeholder="Search" aria-label="Search" />
      <select name="category" defaultValue={get('category')} aria-label="Category">
        <option value="">All categories</option>{categories.map(c => <option key={c.name}>{c.name}</option>)}</select>
      <input name="minPrice" type="number" min="0" defaultValue={get('minPrice')} placeholder="Min ₹" aria-label="Minimum price" />
      <input name="maxPrice" type="number" min="0" defaultValue={get('maxPrice')} placeholder="Max ₹" aria-label="Maximum price" />
      <select name="sort" defaultValue={get('sort') || 'newest'} aria-label="Sort">
        <option value="newest">Newest</option><option value="price_asc">Price: low to high</option><option value="price_desc">Price: high to low</option></select>
      <select name="inStock" defaultValue={get('inStock')} aria-label="Availability">
        <option value="">All items</option><option value="true">In stock only</option></select>
      <button className="btn">Apply</button>
    </form>
    {loading ? <div className="empty card">Loading…</div>
      : error ? <div className="empty card">{error} <button className="btn s" onClick={() => setRetry(retry + 1)}>Retry</button></div>
        : <>
          <p>{data.total} products found</p>
          <div className="grid">{data.products.map(p => <ProductCard key={p.id} p={p} onAdd={add} />)}</div>
          {!data.products.length && <div className="empty card">No products match these filters.</div>}
          {data.totalPages > 1 && <div style={{ display: 'flex', justifyContent: 'center', alignItems: 'center', gap: 14, marginTop: 20 }}>
            <button className="btn s o" disabled={page <= 1} onClick={() => go(page - 1)}>Previous</button>
            <span>Page {page} of {data.totalPages}</span>
            <button className="btn s o" disabled={page >= data.totalPages} onClick={() => go(page + 1)}>Next</button>
          </div>}
        </>}
  </div>
}
