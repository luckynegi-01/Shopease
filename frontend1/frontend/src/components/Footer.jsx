import { Link } from 'react-router-dom'
import { base } from '../api'
import './Footer.css'
const SOCIAL = [
  ['LinkedIn', <><rect x="3" y="3" width="18" height="18" rx="3" /><path d="M8 10v7M8 7v.01M12 17v-4a2 2 0 0 1 4 0v4M12 10v7" /></>],
  ['Instagram', <><rect x="3" y="3" width="18" height="18" rx="5" /><circle cx="12" cy="12" r="4" /><path d="M17.5 6.5v.01" /></>],
  ['YouTube', <><path d="M21.6 8.2a2.6 2.6 0 0 0-1.8-1.8C18.2 6 12 6 12 6s-6.2 0-7.8.4a2.6 2.6 0 0 0-1.8 1.8C2 9.8 2 12 2 12s0 2.2.4 3.8a2.6 2.6 0 0 0 1.8 1.8C5.8 18 12 18 12 18s6.2 0 7.8-.4a2.6 2.6 0 0 0 1.8-1.8c.4-1.6.4-3.8.4-3.8s0-2.2-.4-3.8z" /><path d="m10 9.5 4.5 2.5-4.5 2.5z" /></>],
  ['Facebook', <path d="M15 3h-2.5A3.5 3.5 0 0 0 9 6.5V9H6.5v3H9v9h3v-9h2.5l.5-3H12V6.5a.5.5 0 0 1 .5-.5H15z" />]]
const COLS = [
  ['Shop', [['Browse stores', '/store'], ['Features', '/#features'], ['How it works', '/#how'], ['Create account', '/register']]],
  ['Sell', [['Open your store', '/register'], ['Seller login', '/login'], ['Seller FAQ', '/#faq'], ['Contact us', 'mailto:hello@shopease.example']]],
     ['Support', [['Contact Us', '/contact'], ['Privacy Policy', '/privacy'], ['Terms of Use', '/terms'], ['Refund Policy', '/refund-policy'], ['Shipping Policy', '/shipping-policy']]]]
const A = ({ to, children }) => /^(mailto:|#$)/.test(to) ? <a href={to} onClick={to === '#' ? e => e.preventDefault() : undefined}>{children}</a> : <Link to={to}>{children}</Link>
export default function Footer() {
  return <footer className="ft"><div className="wrap">
    <div className="fe">
      {COLS.map(([h, links]) => <div key={h}><h4>{h}</h4><ul>{links.map(([t, to]) => <li key={t}><A to={to}>{t}</A></li>)}</ul></div>)}
      <div className="fl"><span className="brand-mark footer-brand-mark"><img src="/shopease-logo.png" alt="" /></span>ShopEase</div>
    </div>
    <hr />
    <div className="soc">{SOCIAL.map(([n, svg]) => <a key={n} href="#" aria-label={n} onClick={e => e.preventDefault()}><svg viewBox="0 0 24 24">{svg}</svg></a>)}</div>
    <div className="ftb"><span>© {new Date().getFullYear()} ShopEase. All rights reserved.</span>
      <button className="apib" onClick={() => { const v = prompt('Backend URL', base()); if (v) { localStorage.setItem('api', v.replace(/\/$/, '')); location.reload() } }}>API: {base()}</button>
      <span>Made in India 🇮🇳</span></div>
  </div></footer>
}
