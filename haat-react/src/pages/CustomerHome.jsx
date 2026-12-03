import { useEffect } from 'react'
import { Link, useLocation } from 'react-router-dom'
import { useApp } from '../AppContext'
import { Reveal } from '../components/Fx'
import { AllShop } from './Store'
const cats = ['Fashion', 'Home', 'Gifts', 'Crafts', 'Food', 'Books']
const go = id => document.getElementById(id)?.scrollIntoView({ behavior: 'smooth' })
export default function CustomerHome() {
  const { user, cartCount } = useApp(), { hash } = useLocation()
  useEffect(() => { if (hash) setTimeout(() => go(hash.slice(1)), 80) }, [hash])
  const first = (user.name || 'there').split(' ')[0]
  return <>
    <header className="hero"><div className="blob b1" /><div className="blob b2" />
      <div className="wrap hg"><div>
        <h1>{`Fresh finds from every store, ${first}.`.split(' ').map((w, i) => <span key={i}><span className="w" style={{ animationDelay: i * .12 + 's' }}>{w}</span>{' '}</span>)}</h1>
        <p className="l">Everything our sellers listed today is just below. Scroll down, pick what you like and add it to your cart.</p>
        <div className="cta"><button className="btn" onClick={() => go('products')}>Browse products ↓</button><Link className="btn o" to="/dashboard">My dashboard</Link></div></div>
        <div className="stack" aria-hidden="true">
          <div className="pc p1"><div className="im" style={{ background: '#fde7b0' }}>👕</div><b>Fashion</b><span>from local sellers</span><i className="tag">New</i></div>
          <div className="pc p2"><div className="im" style={{ background: '#c9f0ea' }}>☕</div><b>Home & kitchen</b><span>everyday finds</span></div>
          <div className="pc p3"><div className="im" style={{ background: '#dbe4ff' }}>🎁</div><b>Gifts</b><span>handpicked</span></div></div></div></header>
    <div className="mq" aria-hidden="true"><div className="mt">{[0, 1].map(k => cats.map(c => <span key={k + c}>{c} ✦</span>))}</div></div>
    <section className="sec" id="products"><div className="wrap">
      <Reveal><h2>Products from every seller</h2><p className="sub">Listed store by store. Tap a store name to see only that store.</p></Reveal>
      <AllShop /></div></section>
    <section className="sec"><div className="wrap"><Reveal className="card" style={{ textAlign: 'center', padding: '44px 20px' }}>
      <h2>{cartCount > 0 ? `You have ${cartCount} item${cartCount > 1 ? 's' : ''} in your cart` : 'Your cart is empty'}</h2>
      <p className="sub" style={{ margin: '10px auto 22px' }}>Check your cart, orders and purchases in your dashboard.</p>
      <Link className="btn y" to={cartCount > 0 ? '/dashboard/cart' : '/dashboard'}>{cartCount > 0 ? 'Open cart' : 'Open dashboard'}</Link></Reveal></div></section>
  </>
}
