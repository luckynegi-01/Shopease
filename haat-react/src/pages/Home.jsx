import { useEffect } from 'react'
import { Link, useLocation, useNavigate } from 'react-router-dom'
import { Reveal, Counter } from '../components/Fx'
const features = [['🏬', 'Multiple stores', 'Run as many stores as you like from one merchant login.'], ['🛒', 'One cart', 'Add items from different stores and check out once.'], ['📦', 'Safe stock', 'Stock drops atomically at checkout, so you never oversell.'], ['🔐', 'Secure login', 'JWT-protected accounts with separate customer and merchant areas.'], ['📊', 'Order control', 'Confirm, ship or cancel orders; cancelled stock returns automatically.'], ['💳', 'Easy payment', 'Pay from your orders page. Razorpay-ready for production.']]
const steps = [['Create an account', 'Choose customer or merchant.'], ['Open a store', 'Merchants name a store and get a shareable link.'], ['Add products', 'Set price, stock, description and image.'], ['Sell and ship', 'Customers pay, you update order status.']]
const stats = [[120, 'Stores opened', '+'], [8500, 'Products listed', '+'], [24000, 'Orders delivered', '+'], [99, 'Orders without oversell', '%']]
const faq = [['Is it free to start?', 'Creating an account and opening a store has no fee in this version.'], ['Can I buy from two stores at once?', 'Yes. Checkout splits your cart into one order per store.'], ['How do I pay?', 'Open My account → Orders and press Pay. This is a test payment until Razorpay is connected.'], ['Can I hide a product?', 'Yes. Merchants can hide a product without losing its order history.']]
const cats = ['Fashion', 'Home', 'Gifts', 'Crafts', 'Food', 'Books']
export default function Home() {
  const { hash } = useLocation(), nav = useNavigate()
  useEffect(() => { if (hash) setTimeout(() => document.querySelector(hash)?.scrollIntoView({ behavior: 'smooth' }), 50) }, [hash])
  return <>
    <header className="hero"><div className="blob b1" /><div className="blob b2" />
      <div className="wrap hg"><div>
        <h1>{'Your store. Your rules. Every customer.'.split(' ').map((w, i) => <span key={i}><span className="w" style={{ animationDelay: i * .12 + 's' }}>{w}</span>{' '}</span>)}</h1>
        <p className="l">ShopEase lets merchants open their own online store in minutes, and lets customers fill one cart from many stores. One checkout, separate orders, no overselling.</p>
        <div className="cta"><Link className="btn" to="/register">Open your store</Link><Link className="btn o" to="/store">Start shopping</Link></div></div>
        <div className="stack" aria-hidden="true">
          <div className="pc p1"><div className="im" style={{ background: '#fde7b0' }}>👕</div><b>Cotton T-Shirt</b><span>₹499.50</span><i className="tag">New</i></div>
          <div className="pc p2"><div className="im" style={{ background: '#c9f0ea' }}>☕</div><b>Clay Coffee Mug</b><span>₹249</span></div>
          <div className="pc p3"><div className="im" style={{ background: '#dbe4ff' }}>👜</div><b>Jute Tote Bag</b><span>₹349</span></div></div></div></header>
    <div className="mq" aria-hidden="true"><div className="mt">{[0, 1].map(k => cats.map(c => <span key={k + c}>{c} ✦</span>))}</div></div>
    <section className="sec" id="features"><div className="wrap"><Reveal><h2>Everything a small business needs</h2></Reveal><Reveal><p className="sub">Built for Indian sellers: prices in rupees, store-wise orders and stock you can trust.</p></Reveal>
      <div className="grid">{features.map((f, i) => <Reveal key={f[1]} className="card" delay={(i % 3) * .08}><div className="ic">{f[0]}</div><h3>{f[1]}</h3><p style={{ color: 'var(--mut)', margin: '8px 0 0' }}>{f[2]}</p></Reveal>)}</div></div></section>
    <section className="sec" id="how"><div className="wrap"><Reveal><h2>How it works</h2></Reveal><Reveal><p className="sub">From sign-up to first sale in four steps.</p></Reveal>
      <div className="steps">{steps.map((s, i) => <Reveal key={s[0]} className="card" delay={i * .08}><h3>{s[0]}</h3><p style={{ color: 'var(--mut)', margin: '8px 0 0' }}>{s[1]}</p></Reveal>)}</div></div></section>
    <section className="sec"><div className="wrap"><Reveal className="stats">{stats.map(s => <div key={s[1]}><Counter to={s[0]} suffix={s[2]} /><p>{s[1]}</p></div>)}</Reveal></div></section>
    <section className="sec"><div className="wrap"><Reveal><h2>Visit a store</h2><p className="sub">Know a store’s link name? Type it to browse its products.</p></Reveal>
      <Reveal><form className="row" onSubmit={e => { e.preventDefault(); const s = new FormData(e.target).get('slug').trim().toLowerCase(); if (s) nav('/store/' + encodeURIComponent(s)) }}>
        <div><input name="slug" placeholder="e.g. ravi-fashion" required aria-label="Store name" /></div><button className="btn" style={{ flex: '0 0 auto' }}>Open store</button></form></Reveal></div></section>
    <section className="sec" id="faq"><div className="wrap"><Reveal><h2>Questions</h2></Reveal>
      <div style={{ maxWidth: 720, marginTop: 20 }}>{faq.map(q => <Reveal key={q[0]}><details><summary>{q[0]}</summary><p style={{ color: 'var(--mut)', margin: '8px 0 0' }}>{q[1]}</p></details></Reveal>)}</div></div></section>
    <section className="sec"><div className="wrap"><Reveal className="card" style={{ textAlign: 'center', padding: '48px 20px' }}><h2>Ready to start selling?</h2><p className="sub" style={{ margin: '10px auto 22px' }}>Your first store takes about two minutes.</p><Link className="btn y" to="/register">Create free account</Link></Reveal></div></section>
  </>
}
