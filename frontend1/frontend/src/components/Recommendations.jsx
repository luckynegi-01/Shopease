import { useEffect, useRef, useState } from 'react'
import { Link } from 'react-router-dom'
import { api, list, inr } from '../api'
import { useApp } from '../AppContext'
import './recommendations.css'

// Chhota card: sirf photo, naam (2 line), store, price aur button. Description yahan nahi aati,
// poori description product page ke "Description" tab me milti hai.
function MiniCard({ p, onAdd }) {
  const link = '/product/' + p.id, hasImg = /^(https?:|data:|\/)/.test(p.imageUrl || '')
  return <div className="rc-card">
    <Link className="rc-img" to={link} aria-label={p.title}>{hasImg ? <img src={p.imageUrl} alt="" loading="lazy" onError={e => e.target.remove()} /> : (p.imageUrl || '🛍️')}</Link>
    <Link className="rc-title" to={link} title={p.title}>{p.title}</Link>
    {p.storeName && <span className="rc-store">From {p.storeName}</span>}
    <span className="rc-price">{inr(p.price)}</span>
    <span className="rc-stock">{p.stock <= 0 ? 'Out of stock' : p.stock <= 5 ? 'Only ' + p.stock + ' left' : ''}</span>
    <button className="btn s" disabled={p.stock <= 0} onClick={() => onAdd(p.id)}>{p.stock <= 0 ? 'Out of stock' : 'Add to cart'}</button>
  </div>
}

function Row({ title, items, onAdd }) {
  const ref = useRef()
  const scroll = dir => ref.current?.scrollBy({ left: dir * 460, behavior: 'smooth' })
  return <section className="rc">
    <div className="rc-head"><h3>{title}</h3><div className="rc-nav"><button type="button" aria-label="Previous" onClick={() => scroll(-1)}>‹</button><button type="button" aria-label="Next" onClick={() => scroll(1)}>›</button></div></div>
    <div className="rc-row" ref={ref}>{items.map(p => <MiniCard key={p.id} p={p} onAdd={onAdd} />)}</div>
  </section>
}

export default function Recommendations({ id }) {
  const { user, notify, refreshCart } = useApp()
  const [similar, setSimilar] = useState([]), [recent, setRecent] = useState([])

  // doosre product par click karne par page upar se dikhe
  useEffect(() => { window.scrollTo({ top: 0, behavior: 'auto' }) }, [id])

  useEffect(() => {
    let stale = false // doosre product par jaane ke baad purana data na dikhe
    setSimilar([]); setRecent([])
    api(`/api/products/${id}/similar`).then(r => !stale && setSimilar(list(r))).catch(() => {})
    if (user) api(`/api/recently-viewed/${id}`, { method: 'POST' })
      .then(() => api('/api/recently-viewed'))
      .then(r => !stale && setRecent(list(r).filter(p => String(p.id) !== String(id))))
      .catch(() => {}) // ye extra section hai, fail ho to page chalta rahe
    return () => { stale = true }
  }, [id])

  const add = async productId => {
    if (!user) return notify('Please sign in to add items', true)
    try { await api('/api/cart', { method: 'POST', body: { productId, quantity: 1 } }); notify('Added to cart'); refreshCart() }
    catch (x) { notify(x.message, true) }
  }

  return <>
    {similar.length > 0 && <Row title="Similar products" items={similar} onAdd={add} />}
    {recent.length > 0 && <Row title="Recently viewed" items={recent} onAdd={add} />}
  </>
}