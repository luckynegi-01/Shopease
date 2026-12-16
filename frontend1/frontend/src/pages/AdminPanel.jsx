import { useState, useEffect, useRef } from 'react'
import { Routes, Route, NavLink, Link, useNavigate, useLocation, useSearchParams } from 'react-router-dom'
import { api, list, inr, useLoad } from '../api'
import { useApp } from '../AppContext'
import AdminContent from './AdminContent'
import '../admin.css'

const useAd = p => useLoad(() => api(p === 'users' ? '/api/users' : '/api/admin/' + p), [p])
const kind = r => /admin/i.test(r || '') ? 'admin' : /merchant|seller/i.test(r || '') ? 'seller' : 'customer'
const STATUS = ['PENDING', 'CONFIRMED', 'SHIPPED', 'DELIVERED', 'CANCELLED']

function Table({ title, src, cols, actions }) {
  const { notify } = useApp(), { data, loading, error, reload } = src, [q, setQ] = useState('')
  const run = (fn, msg) => async () => { try { await fn(); notify(msg); reload() } catch (e) { notify(e.message, true) } }
  const all = list(data), rows = all.filter(r => JSON.stringify(r).toLowerCase().includes(q.toLowerCase()))
  return <section style={{ marginBottom: 34 }}><div className="bar"><h2 className="h" style={{ margin: 0 }}>{title} <span style={{ color: 'var(--mut)', fontSize: 16 }}>({all.length})</span></h2><input value={q} onChange={e => setQ(e.target.value)} placeholder={`Search ${title.toLowerCase()} (optional)`} aria-label="Search" style={{ marginLeft: 'auto' }} /></div>
    {error ? <div className="card empty">{error}</div>
      : <div className="tw card" style={{ maxHeight: 420, overflowY: 'auto' }}><table><thead><tr>{cols.map(c => <th key={c[0]}>{c[0]}</th>)}<th /></tr></thead><tbody>
        {loading ? <tr><td colSpan="9" className="empty">Loading…</td></tr> : rows.map(r => <tr key={r.id}>{cols.map(c => <td key={c[0]}>{c[1](r)}</td>)}<td style={{ whiteSpace: 'nowrap' }}>{actions(r, run)}</td></tr>)}
        {!loading && !rows.length && <tr><td colSpan="9" className="empty">Nothing here.</td></tr>}</tbody></table></div>}</section>
}

const del = (url, what) => (r, run) => <button className="btn s d" onClick={() => confirm(`Delete this ${what}?`) && run(() => api(url(r), { method: 'DELETE' }), what + ' deleted')()}>Delete</button>

const Users = ({ src }) => <Table title="Users" src={src} cols={[['ID', r => r.id], ['Name', r => r.name], ['Email', r => r.email], ['Role', r => <span className={'role ' + kind(r.role)}>{r.role}</span>]]}
  actions={(r, run) => <><select value={(r.role || '').toLowerCase()} onChange={e => run(() => api(`/api/users/${r.id}`, { method: 'PUT', body: { role: e.target.value } }), 'Role updated')()} style={{ width: 120 }}>{['customer', 'merchant', 'admin'].map(x => <option key={x}>{x}</option>)}</select>{' '}{del(x => `/api/users/${x.id}`, 'user')(r, run)}</>} />

const Stores = ({ src }) => <Table title="Stores" src={src} cols={[['ID', r => r.id], ['Name', r => r.name], ['Link', r => '/' + r.slug], ['Owner', r => r.ownerEmail]]} actions={del(r => `/api/admin/stores/${r.id}`, 'store')} />

const Products = ({ src }) => <Table title="Products" src={src} cols={[['ID', r => r.id], ['Title', r => r.title], ['Price', r => inr(r.price)], ['Stock', r => r.stock], ['Store', r => r.storeName], ['Status', r => r.active ? 'Visible' : 'Hidden']]}
  actions={(r, run) => <button className={'btn s ' + (r.active ? 'd' : 'o')} onClick={() => run(() => api('/api/products/' + r.id, { method: 'PATCH', body: { active: !r.active } }), r.active ? 'Product hidden' : 'Product visible')()}>{r.active ? 'Hide' : 'Show'}</button>} />

const Orders = ({ src }) => <Table title="Orders" src={src} cols={[['Order', r => '#' + r.id], ['Store', r => r.storeName], ['Customer', r => r.customerEmail], ['Total', r => inr(r.total)], ['Fee 10%', r => inr(r.commission)], ['Payment', r => r.paymentStatus], ['Status', r => <span className={'badge ' + r.status}>{r.status}</span>], ['Refund', r => r.refundStatus || '-']]}
  actions={(r, run) => <><select value={r.status} onChange={e => run(() => api(`/api/orders/${r.id}/status`, { method: 'PATCH', body: { status: e.target.value } }), 'Order updated')()} style={{ width: 140 }}>{STATUS.map(x => <option key={x}>{x}</option>)}</select>
    {r.refundStatus === 'FAILED' && <>{' '}<button className="btn s d" onClick={run(() => api(`/api/orders/${r.id}/retry-refund`, { method: 'POST' }), 'Refund started')}>Retry refund</button></>}</>} />

const solo = (C, p) => function Solo() { return <C src={useAd(p)} /> }
const UsersP = solo(Users, 'users'), StoresP = solo(Stores, 'stores'), ProductsP = solo(Products, 'products'), OrdersP = solo(Orders, 'orders')

function Everything() {
  const u = useAd('users'), s = useAd('stores'), p = useAd('products'), o = useAd('orders'), U = list(u.data), O = list(o.data)
  const paid = O.filter(x => x.paymentStatus === 'PAID' && x.status !== 'CANCELLED')
  const rev = paid.reduce((t, x) => t + Number(x.total), 0)
  const profit = paid.reduce((t, x) => t + Number(x.commission || 0), 0)
  const k = [['Users', U.length], ['Customers', U.filter(x => kind(x.role) === 'customer').length], ['Sellers', U.filter(x => kind(x.role) === 'seller').length], ['Stores', list(s.data).length], ['Products', list(p.data).length], ['Orders', O.length], ['Paid sales', inr(rev)], ['Admin profit (10%)', inr(profit)]]
  return <><h2 className="h">Everything on the platform</h2><div className="grid" style={{ marginBottom: 30 }}>{k.map(([l, v]) => <div className="card kpi" key={l}><span>{l}</span><b>{v}</b></div>)}</div>
    <Users src={u} /><Stores src={s} /><Products src={p} /><Orders src={o} /></>
}

/* ================= Naya dashboard ================= */
const num = n => Number(n || 0).toLocaleString('en-IN')
const fmtC = n => { const f = (v, s) => v.toFixed(1).replace(/\.0$/, '') + s; return n >= 1e7 ? f(n / 1e7, 'Cr') : n >= 1e5 ? f(n / 1e5, 'L') : n >= 1e3 ? f(n / 1e3, 'K') : String(Math.round(n)) }
const nice = m => { const p = 10 ** Math.floor(Math.log10(m || 1)); return ([1, 2, 2.5, 5, 10].find(x => x * p >= m) || 10) * p }
const sd = d => new Date(d + 'T00:00:00').toLocaleDateString('en-IN', { day: '2-digit', month: 'short' })
const bucket = (s, size) => { const out = []; for (let i = 0; i < s.length; i += size) { const g = s.slice(i, i + size); out.push({ label: g.length > 1 ? sd(g[0].date) + ' – ' + sd(g[g.length - 1].date) : sd(g[0].date), at: g[0].date, sales: g.reduce((t, p) => t + Number(p.sales), 0), orders: g.reduce((t, p) => t + p.orders, 0) }) } return out }
const PERIODS = [['7D', 7], ['30D', 30], ['3M', 90], ['1Y', 365]]

function Bars({ v }) {
  if (!v || !v.length) return null
  const m = Math.max(...v, 1)
  return <div className="ad-bars">{v.map((x, i) => <i key={i} style={{ height: Math.max(8, x / m * 100) + '%' }} />)}</div>
}
function Kpi({ tone, icon, label, value, change, bars }) {
  const up = change >= 0
  return <div className={'ad-kpi ' + tone}><div className="ico">{icon}</div><div className="mid"><span>{label}</span><b>{value}</b>
    <em className={up ? 'up' : 'dn'}>{up ? '↑' : '↓'} {Math.abs(change)}%</em></div><Bars v={bars} /></div>
}

function SalesChart({ series, days, setDays }) {
  const [hi, setHi] = useState(null)
  const pts = bucket(series, days <= 31 ? 1 : days <= 90 ? 3 : 7)
  const W = 640, H = 250, L = 50, R = 14, T = 14, B = 28, n = pts.length
  const max = nice(Math.max(...pts.map(p => p.sales), 1))
  const x = i => L + (n > 1 ? i * (W - L - R) / (n - 1) : (W - L - R) / 2), y = v => T + (H - T - B) * (1 - v / max)
  const P = pts.map((p, i) => [x(i), y(p.sales)])
  const line = P.reduce((d, [px, py], i) => i === 0 ? `M${px},${py}` : d + ` C${(P[i - 1][0] + px) / 2},${P[i - 1][1]} ${(P[i - 1][0] + px) / 2},${py} ${px},${py}`, '')
  const area = n ? `${line} L${x(n - 1)},${y(0)} L${x(0)},${y(0)} Z` : ''
  const move = e => { const r = e.currentTarget.getBoundingClientRect(), px = (e.clientX - r.left) / r.width * W; setHi(Math.max(0, Math.min(n - 1, Math.round((px - L) / ((W - L - R) / Math.max(n - 1, 1)))))) }
  const ticks = [0, .25, .5, .75, 1], xl = n > 1 ? [0, .25, .5, .75, 1].map(f => Math.round(f * (n - 1))) : [0]
  const empty = pts.every(p => p.sales === 0)
  return <div className="ad-card"><h3>📊 Sales Overview<div className="ad-tabs">{PERIODS.map(([l, d]) => <button key={d} className={days === d ? 'on' : ''} onClick={() => setDays(d)}>{l}</button>)}</div></h3>
    <div className="ad-chart"><svg viewBox={`0 0 ${W} ${H}`} onMouseMove={move} onMouseLeave={() => setHi(null)} role="img" aria-label="Sales chart">
      <defs><linearGradient id="adg" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stopColor="#6d4aff" stopOpacity=".35" /><stop offset="1" stopColor="#6d4aff" stopOpacity="0" /></linearGradient></defs>
      {ticks.map(f => <g key={f}><line x1={L} x2={W - R} y1={y(max * f)} y2={y(max * f)} stroke="currentColor" opacity=".12" /><text x={L - 8} y={y(max * f) + 4} textAnchor="end" fontSize="11" fill="currentColor" opacity=".6">{f ? '₹' + fmtC(max * f) : '0'}</text></g>)}
      {xl.map(i => pts[i] && <text key={i} x={x(i)} y={H - 8} textAnchor="middle" fontSize="11" fill="currentColor" opacity=".6">{sd(pts[i].at)}</text>)}
      {n > 0 && <><path d={area} fill="url(#adg)" /><path d={line} fill="none" stroke="#6d4aff" strokeWidth="2.5" strokeLinecap="round" /></>}
      {hi != null && pts[hi] && <><line x1={x(hi)} x2={x(hi)} y1={T} y2={H - B} stroke="#6d4aff" opacity=".35" strokeDasharray="4" /><circle cx={x(hi)} cy={y(pts[hi].sales)} r="5" fill="#6d4aff" stroke="#fff" strokeWidth="2" /></>}
    </svg>
      {hi != null && pts[hi] && <div className="ad-tip" style={{ left: x(hi) / W * 100 + '%', top: y(pts[hi].sales) / H * 100 + '%' }}><b>{inr(pts[hi].sales)}</b>{pts[hi].label} · {pts[hi].orders} orders</div>}
      {empty && <p style={{ textAlign: 'center', color: 'var(--mut)', margin: '-8px 0 0' }}>No paid sales in this period yet.</p>}</div></div>
}

function TopProducts({ items }) {
  const m = Math.max(...items.map(i => i.sold), 1)
  return <div className="ad-card ad-top5"><h3>🏆 Top Selling Products<Link to="/admin/products">View All →</Link></h3>
    {items.map(p => <div className="it" key={p.id}>{p.imageUrl ? <img src={p.imageUrl} alt="" /> : <div className="ph">🛍️</div>}
      <div style={{ minWidth: 0 }}><div className="nm" title={p.title}>{p.title}</div><div className="ad-track"><i style={{ width: p.sold / m * 100 + '%' }} /></div></div><span className="sold">{num(p.sold)} sold</span></div>)}
    {!items.length && <p style={{ color: 'var(--mut)' }}>No paid sales in this period yet.</p>}</div>
}

const QA = [['🏬', 'Manage Stores', '/admin/stores'], ['🛒', 'View Orders', '/admin/orders'], ['👥', 'Manage Users', '/admin/users'], ['🏷️', 'Add Coupon', '/admin/coupons'],
  ['📊', 'Sales Report', '/admin/reports'], ['🖼️', 'Categories & Banners', '/admin/categories'], ['💸', 'Payouts', '/admin/payouts'], ['🚚', 'Delivery Areas', '/admin/delivery']]

function Stars({ n }) { return <span className="s">{'★'.repeat(n)}{'☆'.repeat(5 - n)}</span> }

function Dashboard({ dash, days, setDays }) {
  const { user } = useApp(), d = dash.data
  const first = (user.name || user.email || 'Admin').split(/[ @]/)[0]
  const head = <div className="ad-head"><div><h1>👋 Welcome Back, {first}!</h1><p>Here's what's happening with your ShopEase store today.</p></div>
    <select value={days} onChange={e => setDays(+e.target.value)} aria-label="Period"><option value={7}>Last 7 Days</option><option value={30}>Last 30 Days</option><option value={90}>Last 90 Days</option><option value={365}>Last 1 Year</option></select></div>
  if (!d) return <>{head}{dash.error ? <div className="card empty">{dash.error} <button className="btn s" onClick={dash.reload}>Retry</button></div> : <div className="empty">Loading dashboard…</div>}</>
  const eight = f => { const s = d.series, k = Math.max(1, Math.ceil(s.length / 8)), o = []; for (let i = 0; i < s.length; i += k) o.push(s.slice(i, i + k).reduce((t, p) => t + f(p), 0)); return o.slice(-8) }
  return <>{head}
    <div className="ad-kpis">
      <Kpi tone="" icon="🛒" label="Total Sales" value={inr(d.sales.value)} change={d.sales.change} bars={eight(p => Number(p.sales))} />
      <Kpi tone="blue" icon="📦" label="Total Orders" value={num(d.orders.value)} change={d.orders.change} bars={eight(p => p.orders)} />
      <Kpi tone="green" icon="👥" label="Total Customers" value={num(d.customers.value)} change={d.customers.change} />
      <Kpi tone="orange" icon="⏳" label="Pending Orders" value={num(d.pending.value)} change={d.pending.change} />
    </div>
    <div className="ad-row ad-r1"><SalesChart series={d.series} days={days} setDays={setDays} /><TopProducts items={d.topProducts} /></div>
    <div className="ad-row ad-r2">
      <div className="ad-card"><h3>🛍️ Recent Orders<Link to="/admin/orders">View All →</Link></h3><div style={{ overflowX: 'auto' }}><table className="ad-t"><thead><tr><th>Order</th><th>Customer</th><th>Amount</th><th>Status</th><th>Date</th></tr></thead><tbody>
        {d.recentOrders.map(o => <tr key={o.id}><td><Link to="/admin/orders">#{o.id}</Link></td><td>{o.customer}</td><td>{inr(o.amount)}</td><td><span className={'ad-st ' + o.status}>{o.status}</span></td><td>{sd(o.date)}</td></tr>)}
        {!d.recentOrders.length && <tr><td colSpan="5" style={{ color: 'var(--mut)' }}>No orders yet.</td></tr>}</tbody></table></div></div>
      <div className="ad-card"><h3>⚡ Quick Actions</h3><div className="ad-qa">{QA.map(([i, l, to]) => <Link key={l} to={to}><span>{i}</span>{l}</Link>)}</div></div>
      <div className="ad-card ad-attn"><h3>🚨 Needs Attention</h3>
        <Link className="ln" to="/admin/orders"><span>Pending orders</span><b>{num(d.pending.value)}</b></Link>
        <Link className="ln" to="/admin/inventory"><span>Low / out of stock</span><b>{num(d.lowStockCount)}</b></Link>
        <Link className="ln" to="/admin/reviews"><span>Latest reviews</span><b>{d.recentReviews.length}</b></Link>
        <Link className="ln" to="/admin/payouts"><span>Seller payouts</span><b>→</b></Link></div>
    </div>
    <div className="ad-row ad-r3">
      <div className="ad-card"><h3>📉 Low Stock Alerts<Link to="/admin/inventory">Inventory →</Link></h3>
        {d.lowStock.map(p => <div className="ad-low" key={p.id}><span>{p.title}</span><span className={'ad-pill' + (p.stock === 0 ? ' z' : '')}>{p.stock === 0 ? 'Out of stock' : p.stock + ' left'}</span></div>)}
        {!d.lowStock.length && <p style={{ color: 'var(--mut)' }}>All products are well stocked 🎉</p>}</div>
      <div className="ad-card"><h3>⭐ Latest Reviews<Link to="/admin/reviews">View All →</Link></h3>
        {d.recentReviews.map(r => <div className="ad-rv" key={r.id}><Stars n={r.rating} /> <b>{r.name}</b> on {r.product}<br /><span style={{ color: 'var(--mut)' }}>{r.comment}</span></div>)}
        {!d.recentReviews.length && <p style={{ color: 'var(--mut)' }}>No reviews yet.</p>}</div>
    </div></>
}

/* ---------- Baaki pages (purane tables hi use hote hain) ---------- */
const Inventory = ({ src }) => <Table title="Inventory" src={{ ...src, data: [...list(src.data)].sort((a, b) => a.stock - b.stock) }}
  cols={[['ID', r => r.id], ['Title', r => r.title], ['Store', r => r.storeName], ['Stock', r => <span className={'ad-pill' + (r.stock === 0 ? ' z' : '')} style={r.stock > 5 ? { background: '#dcfce7', color: '#166534' } : null}>{r.stock === 0 ? 'Out of stock' : r.stock}</span>], ['Status', r => r.active ? 'Visible' : 'Hidden']]}
  actions={(r, run) => <button className={'btn s ' + (r.active ? 'd' : 'o')} onClick={() => run(() => api('/api/products/' + r.id, { method: 'PATCH', body: { active: !r.active } }), r.active ? 'Product hidden' : 'Product visible')()}>{r.active ? 'Hide' : 'Show'}</button>} />
const InventoryP = solo(Inventory, 'products')
function ReviewsP() {
  const src = useLoad(() => api('/api/admin/dashboard/reviews'), [])
  return <Table title="Reviews" src={src} cols={[['Product', r => r.product], ['Customer', r => r.name], ['Rating', r => <Stars n={r.rating} />], ['Comment', r => r.comment], ['Date', r => r.date]]} actions={() => null} />
}
function Notifications({ dash }) {
  const d = dash.data
  if (!d) return <div className="empty">Loading…</div>
  return <><div className="ad-head"><div><h1>🔔 Notifications</h1><p>Things that need your attention</p></div></div>
    <div className="ad-card" style={{ marginBottom: 18 }}><h3>⏳ Pending orders</h3><p>{d.pending.value} order(s) are waiting. <Link to="/admin/orders"><b>Open orders →</b></Link></p></div>
    <div className="ad-card" style={{ marginBottom: 18 }}><h3>📉 Low stock ({d.lowStockCount})</h3>{d.lowStock.map(p => <div className="ad-low" key={p.id}><span>{p.title}</span><span className={'ad-pill' + (p.stock === 0 ? ' z' : '')}>{p.stock === 0 ? 'Out of stock' : p.stock + ' left'}</span></div>)}{!d.lowStock.length && <p>Nothing low on stock.</p>}</div>
    <div className="ad-card"><h3>⭐ New reviews</h3>{d.recentReviews.map(r => <div className="ad-rv" key={r.id}><Stars n={r.rating} /> <b>{r.name}</b> on {r.product}<br />{r.comment}</div>)}{!d.recentReviews.length && <p>No reviews yet.</p>}</div></>
}
function SearchPage() {
  const [sp] = useSearchParams(), raw = (sp.get('q') || '').trim().toLowerCase(), q = raw.replace(/^#/, '')
  const u = useAd('users'), s = useAd('stores'), p = useAd('products'), o = useAd('orders')
  const pick = (src, f) => q ? list(src.data).filter(r => f(r).toLowerCase().includes(q)).slice(0, 8) : []
  const G = ({ t, to, rows, f }) => <div className="ad-card" style={{ marginBottom: 16 }}><h3>{t} ({rows.length})<Link to={to}>Open →</Link></h3>{rows.map(r => <div className="ad-low" key={r.id}><span>{f(r)}</span></div>)}{!rows.length && <p style={{ color: 'var(--mut)', margin: 0 }}>No match</p>}</div>
  return <><div className="ad-head"><div><h1>Search results</h1><p>{q ? `for "${sp.get('q')}"` : 'Type something in the search box above'}</p></div></div>
    <G t="Orders" to="/admin/orders" rows={pick(o, r => `#${r.id} ${r.customerEmail} ${r.storeName}`)} f={r => `#${r.id} · ${r.customerEmail} · ${inr(r.total)} · ${r.status}`} />
    <G t="Products" to="/admin/products" rows={pick(p, r => `${r.title} ${r.storeName}`)} f={r => `${r.title} · ${r.storeName} · ${inr(r.price)}`} />
    <G t="Users" to="/admin/users" rows={pick(u, r => `${r.name} ${r.email}`)} f={r => `${r.name} · ${r.email} · ${r.role}`} />
    <G t="Stores" to="/admin/stores" rows={pick(s, r => `${r.name} ${r.slug} ${r.ownerEmail}`)} f={r => `${r.name} · /${r.slug} · ${r.ownerEmail}`} /></>
}

/* ---------- Layout: sidebar + topbar ---------- */
const NAV = [
  { to: '/admin', ico: '▦', label: 'Dashboard', end: true },
  { key: 'p', ico: '📦', label: 'Products', sub: [['/admin/products', 'All Products'], ['/admin/categories', 'Categories & Banners']] },
  { to: '/admin/orders', ico: '🛒', label: 'Orders', badge: 'pending' },
  { to: '/admin/users', ico: '👥', label: 'Users & Customers' },
  { to: '/admin/stores', ico: '🏬', label: 'Stores' },
  { to: '/admin/inventory', ico: '🗃️', label: 'Inventory', badge: 'low' },
  { to: '/admin/coupons', ico: '🏷️', label: 'Coupons' },
  { to: '/admin/reviews', ico: '⭐', label: 'Reviews' },
  { to: '/admin/reports', ico: '📊', label: 'Sales Report' },
  { to: '/admin/payouts', ico: '💸', label: 'Payouts' },
  { key: 's', ico: '⚙️', label: 'Settings', sub: [['/admin/delivery', 'Delivery Areas'], ['/admin/security', 'Access & Fraud'], ['/admin/audit', 'Audit Trail'], ['/admin/everything', 'All Data Overview']] },
  { to: '/admin/notifications', ico: '🔔', label: 'Notifications', badge: 'alerts' }]

export default function AdminPanel() {
  const { user, logout, dark, setDark } = useApp(), nav = useNavigate(), { pathname } = useLocation()
  const [days, setDays] = useState(30), [open, setOpen] = useState(false), [coll, setColl] = useState(false), [menu, setMenu] = useState(false), [grp, setGrp] = useState({}), [q, setQ] = useState('')
  const [last, setLast] = useState(null), ref = useRef()
  const dash = useLoad(() => api('/api/admin/dashboard?days=' + days), [days])
  useEffect(() => { if (dash.data) setLast(dash.data) }, [dash.data])
  useEffect(() => { setOpen(false); setMenu(false) }, [pathname])
  useEffect(() => { const k = e => { if ((e.ctrlKey || e.metaKey) && e.key.toLowerCase() === 'k') { e.preventDefault(); ref.current?.focus() } }; addEventListener('keydown', k); return () => removeEventListener('keydown', k) }, [])
  const d = dash.data || last, dd = { ...dash, data: d }
  const bd = { pending: d?.pending.value, low: d?.lowStockCount, alerts: d ? d.pending.value + d.lowStockCount : 0 }
  const name = user.name || user.email || 'Admin'
  const submit = e => { e.preventDefault(); nav('/admin/search?q=' + encodeURIComponent(q.trim())) }
  return <div className={'ad' + (coll ? ' coll' : '') + (open ? ' open' : '')}>
    <aside className="ad-side"><div className="ad-logo"><img src="/shopease-logo.png" alt="" />ShopEase</div>
      <nav className="ad-nav">{NAV.map(n => n.sub ? <div key={n.key}>
        <button className="grp" onClick={() => setGrp({ ...grp, [n.key]: !(grp[n.key] ?? n.sub.some(s => pathname.startsWith(s[0]))) })}><span className="ico">{n.ico}</span>{n.label}<span className={'chev' + ((grp[n.key] ?? n.sub.some(s => pathname.startsWith(s[0]))) ? ' o' : '')}>▼</span></button>
        {(grp[n.key] ?? n.sub.some(s => pathname.startsWith(s[0]))) && <div className="sub">{n.sub.map(([to, l]) => <NavLink key={to} to={to}>{l}</NavLink>)}</div>}</div>
        : <NavLink key={n.to} to={n.to} end={n.end}><span className="ico">{n.ico}</span>{n.label}{n.badge && bd[n.badge] > 0 && <span className="ad-bdg">{bd[n.badge]}</span>}</NavLink>)}</nav>
      <button className="ad-out" onClick={() => logout()}>↪ Logout</button></aside>
    <div className="ad-ov" onClick={() => setOpen(false)} />
    <div className="ad-main">
      <header className="ad-top"><button className="ham" aria-label="Menu" onClick={() => innerWidth <= 860 ? setOpen(!open) : setColl(!coll)}>☰</button>
        <form className="ad-srch" onSubmit={submit}><input ref={ref} value={q} onChange={e => setQ(e.target.value)} placeholder="Search products, orders, customers… (Ctrl + K)" aria-label="Search" /><small>⌕</small></form>
        <span style={{ flex: 1 }} />
        <button className="ad-ib" aria-label="Notifications" onClick={() => nav('/admin/notifications')}>🔔{bd.alerts > 0 && <span className="ad-bdg">{bd.alerts}</span>}</button>
        <button className="ad-ib" aria-label="Toggle theme" onClick={() => setDark(!dark)}>{dark ? '☀️' : '🌙'}</button>
        <div className="ad-prof"><button onClick={() => setMenu(!menu)}><span className="ad-ava">{name[0].toUpperCase()}</span><div><b>{name.split(/[ @]/)[0]}</b><small>Super Admin</small></div></button>
          {menu && <div className="ad-pm"><div style={{ padding: '6px 10px', fontSize: 12, color: 'var(--mut)', wordBreak: 'break-all' }}>{user.email}</div><button onClick={() => logout()}>↪ Log out</button></div>}</div></header>
      <div className="ad-body"><Routes>
        <Route index element={<Dashboard dash={dd} days={days} setDays={setDays} />} />
        <Route path="users" element={<UsersP />} /><Route path="stores" element={<StoresP />} /><Route path="products" element={<ProductsP />} /><Route path="orders" element={<OrdersP />} />
        <Route path="inventory" element={<InventoryP />} /><Route path="reviews" element={<ReviewsP />} /><Route path="notifications" element={<Notifications dash={dd} />} />
        <Route path="search" element={<SearchPage />} /><Route path="everything" element={<Everything />} />
        <Route path="categories" element={<AdminContent only="catalog" />} /><Route path="coupons" element={<AdminContent only="coupons" />} /><Route path="delivery" element={<AdminContent only="delivery" />} />
        <Route path="reports" element={<AdminContent only="reports" />} /><Route path="payouts" element={<AdminContent only="payouts" />} /><Route path="security" element={<AdminContent only="security" />} />
        <Route path="audit" element={<AdminContent only="audit" />} /><Route path="content" element={<AdminContent />} />
      </Routes></div></div></div>
}