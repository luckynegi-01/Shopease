import { useEffect, useState } from 'react'
import { api, list } from '../api'
import { useApp } from '../AppContext'
import ProductCard from './ProductCard'

export default function Recommendations({ id }) {
  const { user, notify, refreshCart } = useApp()
  const [similar, setSimilar] = useState([]), [recent, setRecent] = useState([])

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

  return [['Similar products', similar], ['Recently viewed', recent]].map(([title, items]) => items.length > 0 &&
    <section key={title} style={{ marginTop: 28 }}>
      <h3>{title}</h3>
      <div className="grid">{items.map(p => <ProductCard key={p.id} p={p} onAdd={add} />)}</div>
    </section>)
}
