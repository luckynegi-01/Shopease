import { Link, useNavigate, useLocation } from 'react-router-dom'
import { useApp } from '../AppContext'
const LABEL = { admin: 'Main admin', seller: 'Seller', customer: 'Customer' }
export default function Shell({ children }) {
  const { user, role, home, logout, cartCount, dark, setDark } = useApp(), nav = useNavigate(), { pathname } = useLocation()
  const shop = () => pathname === '/home' ? document.getElementById('products')?.scrollIntoView({ behavior: 'smooth' }) : nav('/home#products')
  return <>
    <nav><div className="wrap">
      <Link className="logo" to={home} aria-label="ShopEase home"><span className="brand-mark"><img src="/shopease-logo.png" alt="" /></span><span>ShopEase</span></Link><span className={'role ' + role}>{LABEL[role]}</span><span className="sp" />
      {role === 'customer' ? <>
        <button className="ibtn" onClick={shop} aria-label="Shop products" title="Shop">🛍️</button>
        <Link className="ibtn" to="/dashboard" aria-label="My dashboard" title="My dashboard">📊</Link>
        <Link className="ibtn" to="/dashboard/cart" aria-label="Cart" title="Cart">🛒{cartCount > 0 && <span className="bdg">{cartCount}</span>}</Link>
      </> : pathname !== home && <button className="btn s o" onClick={() => nav(home)}>← Back to dashboard</button>}
      <button className="ibtn" onClick={() => setDark(!dark)} aria-label="Toggle theme">{dark ? '☀️' : '🌙'}</button>
      <span className="nl hide">{user.name || user.email}</span>
      <button className="btn s" onClick={() => logout()}>Log out</button>
    </div></nav>
    <main>{children}</main>
  </>
}
