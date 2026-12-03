import { inr } from '../api'
export default function ProductCard({ p, onAdd }) {
  return <div className="card pg">
    <div className="im">{/^(https?:|data:|\/)/.test(p.imageUrl || '') ? <img src={p.imageUrl} alt="" onError={e => e.target.remove()} /> : (p.imageUrl || '🛍️')}</div>
    <b>{p.title}</b><span style={{ color: 'var(--mut)', fontSize: 14 }}>{p.description}</span><span className="price">{inr(p.price)}</span>
    <span style={{ fontSize: 13, color: p.stock > 0 ? 'var(--pri)' : 'var(--bad)' }}>{p.stock > 0 ? p.stock + ' in stock' : 'Out of stock'}</span>
    <button className="btn s" disabled={p.stock <= 0} onClick={() => onAdd(p.id)}>Add to cart</button></div>
}
