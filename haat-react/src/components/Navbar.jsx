import { useState, useEffect } from 'react'
import { Link, NavLink, useNavigate, useLocation } from 'react-router-dom'
import { useApp } from '../AppContext'
export default function Navbar() {
  const { dark, setDark } = useApp(), [open, setOpen] = useState(false), [q, setQ] = useState(''), nav = useNavigate(), loc = useLocation()
  useEffect(() => setOpen(false), [loc.pathname, loc.hash])
  const go = e => { e.preventDefault(); if (q.trim()) { nav('/store/' + encodeURIComponent(q.trim().toLowerCase())); setQ('') } }
  return <nav><div className="wrap">
    <Link className="logo" to="/" aria-label="ShopEase home"><span className="brand-mark"><img src="/shopease-logo.png" alt="" /></span><span>ShopEase</span></Link>
    <div className={'nlinks' + (open ? ' open' : '')}>
      <NavLink className="nl" to="/" end>Home</NavLink><NavLink className="nl" to="/store">Stores</NavLink>
      <Link className="nl" to="/#features">Features</Link><Link className="nl" to="/#how">How it works</Link><Link className="nl" to="/#faq">FAQ</Link>
      <form className="ns ns-mobile" onSubmit={go}><input value={q} onChange={e => setQ(e.target.value)} placeholder="Open store by name…" aria-label="Open store" /></form>
    </div>
    <div className="nr">
      <form className="ns ns-desktop" onSubmit={go}><input value={q} onChange={e => setQ(e.target.value)} placeholder="Open store by name…" aria-label="Open store" /></form>
      <button className="ibtn" onClick={() => setDark(!dark)} aria-label="Toggle theme">{dark ? '☀️' : '🌙'}</button>
      <Link className="ibtn" to="/login" aria-label="Cart">🛒</Link>
      <Link className="btn s" to="/login">Login / Sign up</Link>
      <button className="ibtn burger" onClick={() => setOpen(!open)} aria-label="Menu">{open ? '✕' : '☰'}</button>
    </div>
  </div></nav>
}
