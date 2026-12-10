import { useEffect, useMemo, useState } from 'react'
import { Link, useLocation, useSearchParams } from 'react-router-dom'
import { api, useLoad } from '../api'
import { useApp } from '../AppContext'
import ProductCard from '../components/ProductCard'
import { loadAll } from './Store'

const categories = [
  { name: 'Electronics', icon: '🎧', keywords: /\b(electronic|headphone|earbud|watch|keyboard|mouse|laptop|camera|phone|speaker|charger|gadget|tech)\b/i },
  { name: 'Fashion', icon: '🧥', keywords: /\b(fashion|shirt|clothing|hoodie|jacket|dress|shoe|sneaker|bag|apparel)\b/i },
  { name: 'Home & Living', icon: '🛋️', keywords: /\b(home|living|desk|lamp|kitchen|furniture|sofa|decor|mug|cookware)\b/i },
  { name: 'Beauty & Personal Care', icon: '🧴', keywords: /\b(beauty|skin|personal care|cosmetic|makeup|shampoo|perfume)\b/i },
  { name: 'Sports & Outdoors', icon: '👟', keywords: /\b(sport|outdoor|fitness|running|exercise|camping|yoga)\b/i },
  { name: 'Toys & Games', icon: '🧸', keywords: /\b(toy|game|puzzle|plush|teddy)\b/i },
  { name: 'Automotive', icon: '🚗', keywords: /\b(auto|automotive|car|bike|tire|wheel)\b/i },
  { name: 'Books & Stationery', icon: '📚', keywords: /\b(book|stationery|notebook|pen|paper|journal)\b/i },
  { name: 'Health & Wellness', icon: '💚', keywords: /\b(health|wellness|vitamin|medical|fitness tracker)\b/i },
]

function categoryOf(product) {
  const text = `${product.title || ''} ${product.description || ''}`
  return categories.find(category => category.keywords.test(text))?.name || 'Other'
}

function readWishlist() {
  try {
    const saved = JSON.parse(localStorage.getItem('shopease-wishlist') || '[]')
    return Array.isArray(saved) ? saved.map(String) : []
  } catch {
    return []
  }
}

export default function CustomerHome() {
  const { user, cartCount, refreshCart, notify } = useApp()
  const [params] = useSearchParams()
  const { hash } = useLocation()
  const [category, setCategory] = useState('All')
  const [wishlist, setWishlist] = useState(readWishlist)
  const [showAll, setShowAll] = useState(false)
  const term = params.get('search') || ''
  const wishlistOnly = params.get('view') === 'wishlist'
  const { data, loading, error } = useLoad(() => loadAll(), [])
  const products = data || []
  const firstName = (user.name || 'there').split(' ')[0]

  useEffect(() => {
    if (hash) setTimeout(() => document.getElementById(hash.slice(1))?.scrollIntoView({ behavior: 'smooth' }), 80)
  }, [hash])

  useEffect(() => {
    setCategory('All')
    setShowAll(false)
  }, [term, wishlistOnly])

  const filtered = useMemo(() => products.filter(product => {
    const text = `${product.title || ''} ${product.description || ''} ${product.storeName || ''}`
    const matchesTerm = !term || text.toLowerCase().includes(term.trim().toLowerCase())
    const matchesCategory = category === 'All' || categoryOf(product) === category
    const matchesWishlist = !wishlistOnly || wishlist.includes(String(product.id))
    return matchesTerm && matchesCategory && matchesWishlist
  }), [products, term, category, wishlistOnly, wishlist])

  const toggleWishlist = id => {
    const key = String(id)
    const next = wishlist.includes(key) ? wishlist.filter(item => item !== key) : [...wishlist, key]
    try {
      localStorage.setItem('shopease-wishlist', JSON.stringify(next))
      setWishlist(next)
      notify(next.includes(key) ? 'Added to wishlist' : 'Removed from wishlist')
    } catch (e) {
      notify('Could not update your wishlist in this browser.', true)
    }
  }

  const addToCart = async id => {
    try {
      await api('/api/cart', { method: 'POST', body: { productId: id, quantity: 1 } })
      notify('Added to cart')
      refreshCart()
    } catch (e) {
      notify(e.message, true)
    }
  }

  const visibleProducts = showAll ? filtered : filtered.slice(0, 8)
  const categoryCards = categories.slice(0, 8)

  return <div className="customer-layout wrap">
    <aside className="customer-sidebar" id="category-list">
      <h2>Browse categories</h2>
      <button className={category === 'All' ? 'selected' : ''} onClick={() => setCategory('All')}><span>▦</span> All products <span className="category-count">{products.length}</span></button>
      {categories.map(item => <button key={item.name} className={category === item.name ? 'selected' : ''} onClick={() => setCategory(item.name)}>
        <span>{item.icon}</span>{item.name}<span className="category-count">{products.filter(p => categoryOf(p) === item.name).length}</span>
      </button>)}
      <Link className="sidebar-viewall" to="/store">View all stores <span>→</span></Link>
      <div className="sidebar-help"><span>Need a hand?</span><b>We're here to help.</b><a href="mailto:hello@shopease.example">Contact support →</a></div>
    </aside>

    <div className="customer-content">
      <section className="customer-hero">
        <div className="customer-hero-copy">
          <span className="eyebrow">WELCOME TO SHOPEASE, {firstName.toUpperCase()}</span>
          <h1>Discover. Shop. Enjoy.</h1>
          <p>Find something you'll love from independent stores, all in one place.</p>
          <p className="hero-note">Easy browsing. One cart. Order tracking whenever you need it.</p>
          <a className="btn customer-shop-now" href="#products">Shop now <span>→</span></a>
        </div>
        <div className="customer-hero-art" aria-hidden="true">
          <div className="hero-orbit orbit-one" /><div className="hero-orbit orbit-two" />
          <div className="hero-product hero-headphones">🎧</div><div className="hero-product hero-watch">⌚</div>
          <div className="hero-product hero-phone">📱</div><div className="hero-leaf">🌿</div>
        </div>
        <div className="hero-dots" aria-hidden="true"><i /><i /><i /></div>
      </section>

      <section className="customer-benefits" aria-label="Shopping benefits">
        <div><span>▰</span><p><b>One cart</b><small>Shop across stores</small></p></div>
        <div><span>♢</span><p><b>Secure account</b><small>Your orders in one place</small></p></div>
        <div><span>↩</span><p><b>Order updates</b><small>Track your purchases</small></p></div>
        <div><span>☏</span><p><b>Customer support</b><small>Help when you need it</small></p></div>
      </section>

      <section className="customer-section" id="categories">
        <div className="customer-section-heading"><div><h2>Shop by category</h2><p>Explore the things you love.</p></div><button className="text-link" onClick={() => setCategory('All')}>View all <span>→</span></button></div>
        <div className="customer-categories">{categoryCards.map(item => <button key={item.name} className={category === item.name ? 'active' : ''} onClick={() => { setCategory(item.name); document.getElementById('products')?.scrollIntoView({ behavior: 'smooth' }) }}>
          <span className="category-art">{item.icon}</span><b>{item.name}</b>
        </button>)}</div>
      </section>

      <section className="customer-promo" id="deals">
        <div><span className="eyebrow">MADE FOR YOUR EVERYDAY</span><h2>Good finds, from stores worth knowing.</h2><p>Discover fresh products from ShopEase sellers.</p></div>
        <a className="btn" href="#new-arrivals">Explore new arrivals <span>→</span></a>
      </section>

      {!wishlistOnly && <section className="customer-section" id="new-arrivals">
        <div className="customer-section-heading"><div><h2>New arrivals</h2><p>Recently listed by our sellers.</p></div><a className="text-link" href="#products">Explore all <span>→</span></a></div>
        {loading ? <div className="customer-empty card">Loading products…</div>
          : error ? <div className="customer-empty card">{error}<br /><small>Check that the ShopEase backend is running, then refresh this page.</small></div>
            : products.length ? <div className="grid customer-product-grid">{products.slice(0, 4).map(product => <ProductCard key={product.id} p={product} onAdd={addToCart} onWishlist={toggleWishlist} wishlisted={wishlist.includes(String(product.id))} />)}</div>
              : <div className="customer-empty card">No products yet. Check back soon to discover new finds.</div>}
      </section>}

      <section className="customer-section" id="products">
        <div className="customer-section-heading"><div><h2>{wishlistOnly ? 'Your wishlist' : category !== 'All' ? category : 'Shop all products'}</h2><p>{term ? `Results for “${term}”` : wishlistOnly ? `${wishlist.length} saved item${wishlist.length === 1 ? '' : 's'}` : 'Find your next favorite from our stores.'}</p></div>
          <div className="customer-product-tools">
            {wishlistOnly && <Link className="text-link" to="/home#products">Back to shop</Link>}
            {!wishlistOnly && <button className="text-link" onClick={() => setShowAll(!showAll)}>{showAll ? 'Show less' : 'View all'} <span>→</span></button>}
          </div>
        </div>
        {!loading && !error && <div className="customer-filter-row">
          <button className={category === 'All' ? 'active' : ''} onClick={() => setCategory('All')}>All products</button>
          {categories.slice(0, 5).map(item => <button key={item.name} className={category === item.name ? 'active' : ''} onClick={() => setCategory(item.name)}>{item.name}</button>)}
        </div>}
        {loading ? <div className="customer-empty card">Loading products…</div>
          : error ? <div className="customer-empty card">{error}</div>
            : visibleProducts.length ? <div className="grid customer-product-grid">{visibleProducts.map(product => <ProductCard key={product.id} p={product} onAdd={addToCart} onWishlist={toggleWishlist} wishlisted={wishlist.includes(String(product.id))} />)}</div>
              : <div className="customer-empty card">{wishlistOnly ? 'Your wishlist is empty. Tap the heart on a product to save it here.' : 'No products found. Try another search or category.'}</div>}
        {filtered.length > 8 && !showAll && <button className="btn customer-load-more" onClick={() => setShowAll(true)}>Show all {filtered.length} products</button>}
      </section>

      <section className="customer-cart-callout">
        <div><span className="eyebrow">READY WHEN YOU ARE</span><h2>{cartCount ? `${cartCount} item${cartCount === 1 ? '' : 's'} in your cart` : 'Your next favorite is waiting.'}</h2><p>Manage your cart and follow every order from your customer dashboard.</p></div>
        <Link className="btn" to={cartCount ? '/dashboard/cart' : '/dashboard/orders'}>{cartCount ? 'Open your cart' : 'View your orders'} <span>→</span></Link>
      </section>
    </div>
  </div>
}
