import { Link, useNavigate, useLocation } from 'react-router-dom'
import { useEffect, useState } from 'react'
import { useApp } from '../AppContext'
const LABEL = { admin: 'Main admin', seller: 'Seller', customer: 'Customer' }
export default function Shell({ children }) {
  const { user, role, home, logout, cartCount, dark, setDark } = useApp(), nav = useNavigate(), { pathname } = useLocation()
  const [query, setQuery] = useState('')
  const location = useLocation()
  useEffect(() => setQuery(new URLSearchParams(location.search).get('q') || ''), [location.search])
  if ((role === 'admin' && pathname.startsWith('/admin')) || (role === 'seller' && pathname.startsWith('/seller'))) return <main>{children}</main> 
   const shop = () => pathname === '/home' ? document.getElementById('category-list')?.scrollIntoView({ behavior: 'smooth' }) : nav('/home#category-list')
  return <>
    <nav><div className="wrap">
      {role === 'customer' ? <>
        <Link className="logo customer-logo" to={home} aria-label="ShopEase home"><span className="brand-mark"><img src="/shopease-logo.png" alt="" /></span><span>ShopEase</span></Link>
        <form className="customer-search" onSubmit={e => { e.preventDefault(); nav('/search?q=' + encodeURIComponent(query.trim())) }}>
          <input value={query} onChange={e => setQuery(e.target.value)} placeholder="Search products and stores..." aria-label="Search products and stores" />
          <button type="submit" aria-label="Search">⌕</button>
        </form>
        <div className="customer-actions">
          <Link className="customer-action" to="/dashboard" aria-label="Account"><span>♙</span><small>Account</small></Link>
          <Link className="customer-action" to="/home?view=wishlist#products" aria-label="Wishlist"><span>♡</span><small>Wishlist</small></Link>
          <Link className="customer-action cart-action" to="/dashboard/cart" aria-label={`Cart${cartCount ? `, ${cartCount} items` : ''}`}><span>🛒{cartCount > 0 && <i className="bdg">{cartCount}</i>}</span><small>Cart</small></Link>
          <button className="customer-action customer-action-button" onClick={() => setDark(!dark)} aria-label="Toggle theme"><span>{dark ? '☀️' : '🌙'}</span><small>Theme</small></button>
          <button className="customer-action customer-action-button" onClick={() => logout()} aria-label="Log out"><span>↪</span><small>Log out</small></button>
        </div>
      </> : <>
        <Link className="logo" to={home} aria-label="ShopEase home"><span className="brand-mark"><img src="/shopease-logo.png" alt="" /></span><span>ShopEase</span></Link><span className={'role ' + role}>{LABEL[role]}</span><span className="sp" />
        {pathname !== home && <button className="btn s o" onClick={() => nav(home)}>← Back to dashboard</button>}
        <button className="ibtn" onClick={() => setDark(!dark)} aria-label="Toggle theme">{dark ? '☀️' : '🌙'}</button>
        <span className="nl hide">{user.name || user.email}</span>
        <button className="btn s" onClick={() => logout()}>Log out</button>
      </>}
    </div></nav>
    {role === 'customer' && <div className="customer-nav"><div className="wrap">
      <button type="button" onClick={shop}>☰ <span>Browse Categories</span></button>
      <Link to="/home">Home</Link><Link to="/home#products">Shop</Link><Link to="/home#deals">Deals</Link><Link to="/home#new-arrivals">New Arrivals</Link><Link to="/home#products">Best Sellers</Link><Link to="/dashboard/orders">Track Order</Link><a href="mailto:hello@shopease.example">Contact Us</a>
      <span className="customer-nav-account">{user.name || user.email}</span>
    </div></div>}
    <main>{children}</main>
  </>
}
