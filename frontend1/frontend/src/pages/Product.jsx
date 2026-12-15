import { useState, useEffect } from 'react'
import { useParams, useNavigate, Link } from 'react-router-dom'
import { api, inr, useLoad } from '../api'
import { useApp } from '../AppContext'
import './Product.css'
import useSeo from '../useSeo'
import NotifyMe from '../components/NotifyMe'
import Recommendations from '../components/Recommendations'
import { AskSeller } from '../components/Questions'
import PincodeCheck from '../components/PincodeCheck'
import ReviewList from '../components/ReviewList'
import VariantPicker from '../components/Variants'

const lines = s => (s || '').split('\n').map(x => x.trim()).filter(Boolean)

export default function Product() {
  const { id } = useParams(), nav = useNavigate(), { user, notify, refreshCart } = useApp()
  const { data: p, loading, error } = useLoad(() => api('/api/products/' + id), [id])
  const rv = useLoad(() => api(`/api/products/${id}/reviews`), [id]), reviews = Array.isArray(rv.data) ? rv.data : []
  const [pic, setPic] = useState(0), [qty, setQty] = useState(1), [tab, setTab] = useState('Description'), [showPincodeCheck, setShowPincodeCheck] = useState(false)
  useEffect(() => { setPic(0); setQty(1); setShowPincodeCheck(false) }, [id])
  useSeo(p && {
    title: `${p.title} | ShopEase`,
    description: (p.description || `Buy ${p.title} online at ShopEase`).replace(/\s+/g, ' ').slice(0, 160),
    image: lines(p.images)[0] || p.imageUrl, path: '/product/' + p.id,
    jsonLd: { '@context': 'https://schema.org', '@type': 'Product', name: p.title, description: p.description || p.title,
      image: lines(p.images).length ? lines(p.images) : [p.imageUrl].filter(Boolean), ...(p.brand && { brand: { '@type': 'Brand', name: p.brand } }),
      offers: { '@type': 'Offer', priceCurrency: 'INR', price: p.price, availability: p.stock > 0 ? 'https://schema.org/InStock' : 'https://schema.org/OutOfStock', url: location.origin + '/product/' + p.id } } })
  if (loading) return <div className="empty">Loading…</div>
  if (!p) return <div className="empty">{error || 'Product not found'}</div>
  const pics = lines(p.images).length ? lines(p.images) : [p.imageUrl].filter(Boolean)
  const off = p.mrp > p.price ? Math.round((1 - p.price / p.mrp) * 100) : 0
  const avg = reviews.length ? (reviews.reduce((t, r) => t + r.rating, 0) / reviews.length).toFixed(1) : 0
  const add = async go => {
    if (!user) return nav('/login')
    try { await api('/api/cart', { method: 'POST', body: { productId: p.id, quantity: qty } }); refreshCart(); notify('Added to cart'); if (go) nav('/dashboard/cart') }
    catch (e) { notify(e.message, true) }
  }
  const buyNow = () => user ? setShowPincodeCheck(true) : nav('/login')
  const review = async e => {
    e.preventDefault(); const f = e.target, d = new FormData(f)
    try { await api(`/api/products/${id}/reviews`, { method: 'POST', body: { rating: +d.get('rating'), comment: d.get('comment') } }); notify('Review saved'); f.reset(); rv.reload() }
    catch (x) { notify(x.message, true) }
  }
  return <div className="wrap pd">
    <div className="pd-top">
      <div className="pd-thumbs">{pics.map((s, i) => <button key={s + i} className={i === pic ? 'on' : ''} onClick={() => setPic(i)}>{s.includes('/video/upload/') ? <span aria-label="Video">▶</span> : <img src={s} alt={`Photo ${i + 1}`} />}</button>)}</div>
      <div className="pd-main">{off > 0 && <span className="pd-off">-{off}%</span>}{!pics[pic] ? '🛍️' : pics[pic].includes('/video/upload/')
        ? <video key={pics[pic]} src={pics[pic]} controls playsInline style={{ width: '100%', maxHeight: '100%' }} />
        : <img src={pics[pic]} alt={p.title} />}</div>
      <div>
        {p.brand && <small>{p.brand}</small>}<h1>{p.title}</h1>
        <p>{reviews.length ? `★ ${avg} (${reviews.length} reviews)` : 'No reviews yet'}</p>
        <VariantPicker id={p.id} />
        {p.stock === 0 && <NotifyMe id={p.id} />}
        <AskSeller productId={p.id} />
        <p className="pd-price"><b>{inr(p.price)}</b>{off > 0 && <><s>{inr(p.mrp)}</s><span>{off}% OFF</span></>}</p>
        {p.delivery && <p>🚚 {p.delivery}</p>}
        <ul>{lines(p.features).map(x => <li key={x}>{x}</li>)}</ul>
        {p.stock > 0 ? <>
          <p>Quantity: <button className="btn s o" onClick={() => setQty(Math.max(1, qty - 1))}>−</button> <b>{qty}</b> <button className="btn s o" onClick={() => setQty(Math.min(p.stock, qty + 1))}>+</button></p>
          <div className="pd-buy"><button className="btn" onClick={() => add(false)}>🛒 Add to Cart</button><button className="btn o" onClick={buyNow}>⚡ Buy Now</button></div>
          {showPincodeCheck && <PincodeCheck onAvailable={() => add(true)} />}
        </> : <p><b>Out of stock</b></p>}
        <p>{p.returnPolicy && <>↩ {p.returnPolicy} · </>}<Link to={'/store/' + p.storeSlug}>Visit store</Link></p>
      </div>
    </div>
    <div className="card">
      <div className="pd-tabs">{['Description', 'Specifications', 'Reviews'].map(t => <button key={t} className={t === tab ? 'on' : ''} onClick={() => setTab(t)}>{t}</button>)}</div>
      {tab === 'Description' && <p style={{ whiteSpace: 'pre-line' }}>{p.description || 'No description.'}</p>}
      {tab === 'Specifications' && (lines(p.specs).length ? <table><tbody>{lines(p.specs).map(x => { const [k, ...v] = x.split(':'); return <tr key={x}><th>{k}</th><td>{v.join(':')}</td></tr> })}</tbody></table> : <p>No specifications.</p>)}
      {tab === 'Reviews' && <>
        <ReviewList productId={id} reviews={reviews} />
        {user && <form onSubmit={review}><select name="rating">{[5, 4, 3, 2, 1].map(n => <option key={n} value={n}>{n} ★</option>)}</select><textarea name="comment" maxLength={1000} placeholder="Your review" /><button className="btn s">Submit review</button></form>}
      </>}
    </div>
    <Recommendations id={p.id} />
  </div>
}
