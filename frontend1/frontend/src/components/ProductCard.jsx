import { Link } from 'react-router-dom'
import { inr } from '../api'
export default function ProductCard({ p, onAdd, onWishlist, wishlisted = false }) {
  return <div className="card pg">
    <div className="im"><Link to={'/product/' + p.id}>{/^(https?:|data:|\/)/.test(p.imageUrl || '') ? <img src={p.imageUrl} alt={p.title} onError={e => e.target.remove()} /> : (p.imageUrl || '🛍️')}</Link>
      {onWishlist && <button className={'product-wish' + (wishlisted ? ' active' : '')} type="button" onClick={() => onWishlist(p.id)} aria-label={wishlisted ? 'Remove from wishlist' : 'Add to wishlist'} aria-pressed={wishlisted}>♥</button>}
    </div>
    <Link to={'/product/' + p.id}><b>{p.title}</b></Link>{p.storeName && <Link className="product-store" to={p.storeSlug ? '/store/' + p.storeSlug : '/store'}>From {p.storeName}</Link>}
    <span className="product-description">{p.description}</span><span className="price">{inr(p.price)}</span>
    <span style={{ fontSize: 13, color: p.stock > 0 ? 'var(--pri)' : 'var(--bad)' }}>{p.stock > 0 ? p.stock + ' in stock' : 'Out of stock'}</span>
    <button className="btn s" disabled={p.stock <= 0} onClick={() => onAdd(p.id)}>Add to cart</button></div>
}
