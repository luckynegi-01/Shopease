import { useState, useEffect, useRef } from 'react'
import { Routes, Route, NavLink, Link, Navigate, useNavigate, useLocation, useSearchParams } from 'react-router-dom'
import { api, list, inr, useLoad } from '../api'
import { useApp } from '../AppContext'
import OrderCard from '../components/OrderCard'
import ProductForm, { upload } from '../components/ProductForm'
import BulkUpload from '../components/BulkUpload'
import Analytics from '../components/Analytics'
import Payouts from '../components/Payouts'
import { Inbox } from '../components/Questions'
import { StoreSettings } from '../components/StoreProfile'
import '../admin.css'
import '../seller.css'

/* ---------- Chhote helpers ---------- */
const DAY = 864e5
const num = n => Number(n || 0).toLocaleString('en-IN')
const fmtC = n => { const f = (v, s) => v.toFixed(1).replace(/\.0$/, '') + s; return n >= 1e7 ? f(n / 1e7, 'Cr') : n >= 1e5 ? f(n / 1e5, 'L') : n >= 1e3 ? f(n / 1e3, 'K') : String(Math.round(n)) }
const nice = m => { const p = 10 ** Math.floor(Math.log10(m || 1)); return ([1, 2, 2.5, 5, 10].find(x => x * p >= m) || 10) * p }
const sd = d => new Date(d + 'T00:00:00').toLocaleDateString('en-IN', { day: '2-digit', month: 'short' })
const fdate = t => new Date(t).toLocaleDateString('en-IN', { day: '2-digit', month: 'short', year: 'numeric' })
const istDay = t => new Date(t).toLocaleDateString('en-CA', { timeZone: 'Asia/Kolkata' })
const bucket = (s, size) => { const out = []; for (let i = 0; i < s.length; i += size) { const g = s.slice(i, i + size); out.push({ label: g.length > 1 ? sd(g[0].date) + ' – ' + sd(g[g.length - 1].date) : sd(g[0].date), at: g[0].date, sales: g.reduce((t, p) => t + Number(p.sales), 0), orders: g.reduce((t, p) => t + p.orders, 0) }) } return out }
const PERIODS = [['7D', 7], ['30D', 30], ['3M', 90], ['1Y', 365]]
const live = o => o.paymentStatus === 'PAID' && o.status !== 'CANCELLED'
const valid = o => o.status !== 'CANCELLED'
const needsAction = o => o.status === 'PENDING' && (o.paymentStatus === 'PAID' || o.paymentMethod === 'COD')
const pct = (a, b) => b ? Math.round((a - b) / b * 1000) / 10 : (a ? 100 : 0)
// Excel formula injection se bachav
const csvCell = v => { let s = String(v ?? ''); if (typeof v === 'string' && /^[=+\-@\t\r]/.test(s)) s = "'" + s; return `"${s.replace(/"/g, '""')}"` }
const Stars = ({ n }) => <span className="s">{'★'.repeat(n)}{'☆'.repeat(5 - n)}</span>
const Head = ({ t, p, children }) => <div className="ad-head"><div><h1>{t}</h1>{p && <p>{p}</p>}</div>{children}</div>
const NoStore = () => <div className="empty card">Create a store first under <Link to="/seller/stores"><b>My Stores</b></Link>.</div>
const Picker = ({ stores, slug, set }) => <div style={{ maxWidth: 260, marginBottom: 14 }}><select value={slug} onChange={e => set(e.target.value)} aria-label="Store">{stores.map(s => <option key={s.slug} value={s.slug}>{s.name}</option>)}</select></div>
const Thumb = ({ src }) => src ? <img className="sl-img" src={src} alt="" /> : <div className="sl-img">🛍️</div>
const stockPill = s => <span className={'ad-pill' + (s === 0 ? ' z' : s > 5 ? ' sl-pill-ok' : '')}>{s === 0 ? 'Out of stock' : s > 5 ? s + ' in stock' : s + ' left'}</span>

/* ---------- Data: store, product, order, review ---------- */
function useSellerData(stores) {
  const key = stores.map(s => s.slug).join()
  const src = useLoad(() => stores.length
    ? Promise.all(stores.map(async s => ({ s, p: list(await api(`/api/stores/${s.slug}/products?limit=100`)), o: list(await api('/api/orders/store/' + s.slug)) })))
    : Promise.resolve([]), [key])
  const rows = src.data || []
  const prods = rows.flatMap(x => x.p.map(p => ({ ...p, sn: x.s.name, slug: x.s.slug })))
  const ords = rows.flatMap(x => x.o.map(o => ({ ...o, sn: x.s.name, slug: x.s.slug }))).sort((a, b) => new Date(b.createdAt) - new Date(a.createdAt))
  return { ...src, stores, prods, ords }
}
function useReviews(prods) {
  const top = prods.slice(0, 25), key = top.map(p => p.id).join()
  const src = useLoad(() => top.length
    ? Promise.all(top.map(p => api(`/api/products/${p.id}/reviews`).then(r => list(r).map(x => ({ ...x, product: p.title })), () => []))).then(a => a.flat().sort((x, y) => y.id - x.id))
    : Promise.resolve([]), [key])
  return list(src.data)
}

/* ---------- Dashboard widgets ---------- */
function Bars({ v }) {
  if (!v || !v.length) return null
  const m = Math.max(...v, 1)
  return <div className="ad-bars">{v.map((x, i) => <i key={i} style={{ height: Math.max(8, x / m * 100) + '%' }} />)}</div>
}
function Kpi({ tone, icon, label, value, change, sub, bars }) {
  const up = change >= 0
  return <div className={'ad-kpi ' + tone}><div className="ico">{icon}</div><div className="mid"><span>{label}</span><b>{value}</b>
    {change != null ? <em className={up ? 'up' : 'dn'}>{up ? '↑' : '↓'} {Math.abs(change)}%</em> : sub ? <em style={{ color: 'var(--mut)' }}>{sub}</em> : null}</div><Bars v={bars} /></div>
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
      <defs><linearGradient id="slg" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stopColor="#6d4aff" stopOpacity=".35" /><stop offset="1" stopColor="#6d4aff" stopOpacity="0" /></linearGradient></defs>
      {ticks.map(f => <g key={f}><line x1={L} x2={W - R} y1={y(max * f)} y2={y(max * f)} stroke="currentColor" opacity=".12" /><text x={L - 8} y={y(max * f) + 4} textAnchor="end" fontSize="11" fill="currentColor" opacity=".6">{f ? '₹' + fmtC(max * f) : '0'}</text></g>)}
      {xl.map(i => pts[i] && <text key={i} x={x(i)} y={H - 8} textAnchor="middle" fontSize="11" fill="currentColor" opacity=".6">{sd(pts[i].at)}</text>)}
      {n > 0 && <><path d={area} fill="url(#slg)" /><path d={line} fill="none" stroke="#6d4aff" strokeWidth="2.5" strokeLinecap="round" /></>}
      {hi != null && pts[hi] && <><line x1={x(hi)} x2={x(hi)} y1={T} y2={H - B} stroke="#6d4aff" opacity=".35" strokeDasharray="4" /><circle cx={x(hi)} cy={y(pts[hi].sales)} r="5" fill="#6d4aff" stroke="#fff" strokeWidth="2" /></>}
    </svg>
      {hi != null && pts[hi] && <div className="ad-tip" style={{ left: x(hi) / W * 100 + '%', top: y(pts[hi].sales) / H * 100 + '%' }}><b>{inr(pts[hi].sales)}</b>{pts[hi].label} · {pts[hi].orders} orders</div>}
      {empty && <p style={{ textAlign: 'center', color: 'var(--mut)', margin: '-8px 0 0' }}>No paid sales in this period yet.</p>}</div></div>
}
function TopProducts({ items }) {
  const m = Math.max(...items.map(i => i.sold), 1)
  return <div className="ad-card ad-top5"><h3>🏆 Top Selling Products<Link to="/seller/products">View All →</Link></h3>
    {items.map(p => <div className="it" key={p.id}>{p.imageUrl ? <img src={p.imageUrl} alt="" /> : <div className="ph">🛍️</div>}
      <div style={{ minWidth: 0 }}><div className="nm" title={p.title}>{p.title}</div><div className="ad-track"><i style={{ width: p.sold / m * 100 + '%' }} /></div></div><span className="sold">{num(p.sold)} sold</span></div>)}
    {!items.length && <p style={{ color: 'var(--mut)' }}>No paid sales in this period yet.</p>}</div>
}

const QA = [['➕', 'Add Product', '/seller/add-product'], ['🛒', 'Manage Orders', '/seller/orders'], ['📈', 'View Analytics', '/seller/analytics'], ['🏷️', 'Coupons', '/seller/coupons'],
  ['⚙️', 'Update Store', '/seller/settings'], ['⭐', 'View Reviews', '/seller/reviews'], ['💸', 'Payouts', '/seller/payouts'], ['💬', 'Messages', '/seller/messages']]

function Dashboard({ D, A, revs, days, setDays }) {
  const { user } = useApp()
  const first = (user.name || user.email || 'Seller').split(/[ @]/)[0]
  const head = <div className="ad-head"><div><h1>👋 Welcome Back, {first}!</h1><p>Here's what's happening with your store today.</p></div>
    <select value={days} onChange={e => setDays(+e.target.value)} aria-label="Period"><option value={7}>Last 7 Days</option><option value={30}>Last 30 Days</option><option value={90}>Last 90 Days</option><option value={365}>Last 1 Year</option></select></div>
  if (!D.stores.length) return <>{head}<div className="empty card">Create your first store under <Link to="/seller/stores"><b>My Stores</b></Link> to start selling.</div></>
  const now = Date.now()
  const at = o => +new Date(o.createdAt)
  const cur = D.ords.filter(o => at(o) >= now - days * DAY), prev = D.ords.filter(o => at(o) >= now - 2 * days * DAY && at(o) < now - days * DAY)
  const sum = a => a.filter(live).reduce((t, o) => t + Number(o.total), 0)
  const sales = sum(cur), curOrders = cur.filter(valid).length, prevOrders = prev.filter(valid).length
  const keys = Array.from({ length: days }, (_, i) => istDay(now - (days - 1 - i) * DAY))
  const m = Object.fromEntries(keys.map(k => [k, { date: k, sales: 0, orders: 0 }]))
  cur.filter(valid).forEach(o => { const p = m[istDay(o.createdAt)]; if (p) { p.orders++; if (live(o)) p.sales += Number(o.total) } })
  const series = keys.map(k => m[k])
  const tp = {}
  cur.filter(live).forEach(o => (o.items || []).forEach(i => { const k = i.productId ?? i.title; tp[k] ||= { id: k, title: i.title, imageUrl: i.imageUrl, sold: 0 }; tp[k].sold += i.quantity }))
  const top = Object.values(tp).sort((a, b) => b.sold - a.sold).slice(0, 5)
  const eight = f => { const k = Math.max(1, Math.ceil(series.length / 8)), o = []; for (let i = 0; i < series.length; i += k) o.push(series.slice(i, i + k).reduce((t, p) => t + f(p), 0)); return o.slice(-8) }
  const avg = revs.length ? (revs.reduce((t, r) => t + r.rating, 0) / revs.length).toFixed(1) : '–'
  const liveP = D.prods.filter(p => p.active !== false).length
  return <>{head}
    <div className="ad-kpis">
      <Kpi tone="" icon="🛒" label="Total Sales" value={inr(sales)} change={pct(sales, sum(prev))} bars={eight(p => p.sales)} />
      <Kpi tone="blue" icon="📦" label="Total Orders" value={num(curOrders)} change={pct(curOrders, prevOrders)} bars={eight(p => p.orders)} />
      <Kpi tone="green" icon="🛍️" label="Live Products" value={num(liveP)} sub={`${D.prods.length - liveP} hidden`} />
      <Kpi tone="orange" icon="⭐" label="Store Rating" value={avg} sub={`(${num(revs.length)} reviews)`} />
    </div>
    <div className="ad-row ad-r1"><SalesChart series={series} days={days} setDays={setDays} /><TopProducts items={top} /></div>
    <div className="ad-row ad-r2">
      <div className="ad-card"><h3>🛍️ Recent Orders<Link to="/seller/orders">View All →</Link></h3><div style={{ overflowX: 'auto' }}><table className="ad-t"><thead><tr><th>Order</th><th>Ship to</th><th>Amount</th><th>Status</th><th>Date</th></tr></thead><tbody>
        {D.ords.slice(0, 5).map(o => <tr key={o.id}><td><Link to="/seller/orders">#{o.id}</Link></td><td title={o.shippingAddress}>{(o.shippingAddress || '').slice(0, 22)}</td><td>{inr(o.total)}</td><td><span className={'ad-st ' + o.status}>{o.status}</span></td><td>{fdate(o.createdAt)}</td></tr>)}
        {!D.ords.length && <tr><td colSpan="5" style={{ color: 'var(--mut)' }}>No orders yet.</td></tr>}</tbody></table></div></div>
      <div className="ad-card"><h3>⚡ Quick Actions</h3><div className="ad-qa">{QA.map(([i, l, to]) => <Link key={l} to={to}><span>{i}</span>{l}</Link>)}</div></div>
      <div className="ad-card ad-attn"><h3>🚀 Boost Your Sales</h3>
        <p style={{ margin: '0 0 12px', fontSize: 13, opacity: .85 }}>Add more products, keep stock updated and reply to customers quickly.</p>
        <Link className="ln" to="/seller/orders"><span>Orders to process</span><b>{num(A.pending)}</b></Link>
        <Link className="ln" to="/seller/inventory"><span>Low / out of stock</span><b>{num(A.low.length)}</b></Link>
        <Link className="ln" to="/seller/messages"><span>Unanswered questions</span><b>{num(A.msgs)}</b></Link>
        <Link className="btn s" to="/seller/add-product">Add Product →</Link></div>
    </div>
    <div className="ad-row ad-r3">
      <div className="ad-card"><h3>📉 Low Stock Alerts<Link to="/seller/inventory">Inventory →</Link></h3>
        {A.low.slice(0, 5).map(p => <div className="ad-low" key={p.id}><span>{p.title}</span>{stockPill(p.stock)}</div>)}
        {!A.low.length && <p style={{ color: 'var(--mut)' }}>All products are well stocked 🎉</p>}</div>
      <div className="ad-card"><h3>⭐ Latest Reviews<Link to="/seller/reviews">View All →</Link></h3>
        {revs.slice(0, 4).map(r => <div className="ad-rv" key={r.id}><Stars n={r.rating} /> <b>{r.name}</b> on {r.product}<br /><span style={{ color: 'var(--mut)' }}>{r.comment}</span></div>)}
        {!revs.length && <p style={{ color: 'var(--mut)' }}>No reviews yet.</p>}</div>
    </div></>
}

/* ---------- Products ---------- */
function MyProducts({ D }) {
  const { notify } = useApp(), [sp] = useSearchParams(), [q, setQ] = useState(sp.get('q') || ''), [f, setF] = useState('all'), [ed, setEd] = useState(null)
  useEffect(() => setQ(sp.get('q') || ''), [sp])
  const run = async (fn, msg) => { try { await fn(); notify(msg); D.reload(); return true } catch (e) { notify(e.message, true); return false } }
  const save = async body => { const ok = await run(() => api('/api/products/' + ed.id, { method: 'PATCH', body }), 'Product updated'); if (ok) setEd(null); return ok }
  const hide = p => confirm('Hide this product from the store?') && run(() => api('/api/products/' + p.id, { method: 'DELETE' }), 'Product hidden')
  const show = p => run(() => api('/api/products/' + p.id, { method: 'PATCH', body: { active: true } }), 'Product visible')
  const FILT = { all: 'All', in: 'In stock', low: 'Low stock', out: 'Out of stock', hidden: 'Hidden' }
  const ok = { all: () => true, in: p => p.stock > 5 && p.active !== false, low: p => p.stock > 0 && p.stock <= 5, out: p => p.stock === 0, hidden: p => p.active === false }
  const rows = D.prods.filter(p => ok[f](p) && `${p.title} ${p.brand || ''} ${p.category || ''}`.toLowerCase().includes(q.toLowerCase()))
  if (!D.stores.length) return <NoStore />
  return <><Head t="📦 My Products" p={`${D.prods.length} products in your store${D.stores.length > 1 ? 's' : ''}`}><Link className="btn" to="/seller/add-product">+ Add Product</Link></Head>
    {ed && <div className="ad-card" style={{ marginBottom: 18 }}><h3>✏️ Edit: {ed.title}</h3><ProductForm p={ed} onSave={save} onCancel={() => setEd(null)} /></div>}
    <div className="sl-tools"><input value={q} onChange={e => setQ(e.target.value)} placeholder="Search products…" aria-label="Search products" /></div>
    <div className="sl-filters">{Object.entries(FILT).map(([k, l]) => <button key={k} className={f === k ? 'on' : ''} onClick={() => setF(k)}>{l}</button>)}</div>
    <div className="ad-card" style={{ overflowX: 'auto' }}><table className="ad-t" style={{ minWidth: 720 }}><thead><tr><th>Product</th><th>Category</th>{D.stores.length > 1 && <th>Store</th>}<th>Price</th><th>Stock</th><th>Status</th><th /></tr></thead><tbody>
      {D.busy && !D.prods.length ? <tr><td colSpan="7" className="empty">Loading…</td></tr> : rows.map(p => <tr key={p.id}>
        <td><div className="sl-cell"><Thumb src={p.imageUrl} /><Link to={'/product/' + p.id}>{p.title}</Link></div></td><td>{p.category || '-'}</td>{D.stores.length > 1 && <td>{p.sn}</td>}
        <td>{inr(p.price)}{p.mrp > p.price && <small style={{ color: 'var(--mut)', textDecoration: 'line-through', marginLeft: 6 }}>{inr(p.mrp)}</small>}</td><td>{stockPill(p.stock)}</td><td>{p.active === false ? 'Hidden' : 'Visible'}</td>
        <td style={{ whiteSpace: 'nowrap' }}><button className="btn s o" onClick={() => { setEd(p); window.scrollTo({ top: 0, behavior: 'smooth' }) }}>Edit</button>{' '}
          {p.active === false ? <button className="btn s" onClick={() => show(p)}>Show</button> : <button className="btn s d" onClick={() => hide(p)}>Hide</button>}</td></tr>)}
      {!D.busy && !rows.length && <tr><td colSpan="7" className="empty">No products found.</td></tr>}</tbody></table></div></>
}

function AddProduct({ D, slug, set }) {
  const { notify } = useApp()
  const add = async body => { try { await api(`/api/stores/${slug}/products`, { method: 'POST', body }); notify('Product added'); D.reload(); return true } catch (e) { notify(e.message, true); return false } }
  if (!D.stores.length) return <NoStore />
  return <><Head t="➕ Add Product" p="Add a single product or upload many using a CSV file" />
    <Picker stores={D.stores} slug={slug} set={set} />
    <div className="sl-note">Har sale par 10% platform fee kategi.</div>
    <ProductForm onSave={add} />
    <BulkUpload key={slug} slug={slug} onDone={D.reload} /></>
}

/* ---------- Orders ---------- */
function Orders({ D, slug, set }) {
  const [f, setF] = useState('ALL')
  if (!D.stores.length) return <NoStore />
  const mine = D.ords.filter(o => o.slug === slug), ST = ['ALL', 'PENDING', 'CONFIRMED', 'SHIPPED', 'DELIVERED', 'CANCELLED']
  const rows = mine.filter(o => f === 'ALL' || o.status === f)
  return <><Head t="🛒 Orders" p="Process, ship and track your store orders" />
    <Picker stores={D.stores} slug={slug} set={set} />
    <div className="sl-filters">{ST.map(s => <button key={s} className={f === s ? 'on' : ''} onClick={() => setF(s)}>{s === 'ALL' ? 'All' : s[0] + s.slice(1).toLowerCase()} ({s === 'ALL' ? mine.length : mine.filter(o => o.status === s).length})</button>)}</div>
    {D.busy && !D.ords.length ? <div className="empty">Loading…</div> : rows.length ? rows.map(x => <OrderCard key={x.id} o={x} admin done={D.reload} />) : <div className="empty card">No orders here.</div>}</>
}

/* ---------- Inventory ---------- */
function Inventory({ D }) {
  const { notify } = useApp(), [v, setV] = useState({}), [q, setQ] = useState('')
  if (!D.stores.length) return <NoStore />
  const rows = D.prods.filter(p => `${p.title} ${p.category || ''}`.toLowerCase().includes(q.toLowerCase())).sort((a, b) => a.stock - b.stock)
  const out = D.prods.filter(p => p.stock === 0).length, low = D.prods.filter(p => p.stock > 0 && p.stock <= 5).length
  const save = async p => {
    try { await api('/api/products/' + p.id, { method: 'PATCH', body: { stock: Number(v[p.id]) } }); notify('Stock updated'); setV(x => { const n = { ...x }; delete n[p.id]; return n }); D.reload() }
    catch (e) { notify(e.message, true) }
  }
  const bad = p => v[p.id] === undefined || v[p.id] === '' || !Number.isInteger(Number(v[p.id])) || Number(v[p.id]) < 0
  return <><Head t="🗃️ Inventory" p="Keep your stock numbers up to date" />
    <div className="ad-kpis" style={{ gridTemplateColumns: 'repeat(auto-fit,minmax(200px,1fr))' }}>
      <Kpi tone="" icon="📦" label="Total products" value={num(D.prods.length)} />
      <Kpi tone="orange" icon="📉" label="Low stock (1–5)" value={num(low)} />
      <Kpi tone="" icon="🚫" label="Out of stock" value={num(out)} /></div>
    <div className="sl-tools"><input value={q} onChange={e => setQ(e.target.value)} placeholder="Search inventory…" aria-label="Search inventory" /></div>
    <div className="ad-card" style={{ overflowX: 'auto' }}><table className="ad-t" style={{ minWidth: 560 }}><thead><tr><th>Product</th>{D.stores.length > 1 && <th>Store</th>}<th>Status</th><th>Stock</th><th>Update stock</th></tr></thead><tbody>
      {rows.map(p => <tr key={p.id}><td><div className="sl-cell"><Thumb src={p.imageUrl} />{p.title}</div></td>{D.stores.length > 1 && <td>{p.sn}</td>}<td>{p.active === false ? 'Hidden' : 'Visible'}</td><td>{stockPill(p.stock)}</td>
        <td><div className="sl-stock"><input type="number" min="0" value={v[p.id] ?? p.stock} onChange={e => setV({ ...v, [p.id]: e.target.value })} aria-label={'Stock for ' + p.title} />
          <button className="btn s" disabled={bad(p)} onClick={() => save(p)}>Save</button></div></td></tr>)}
      {!rows.length && <tr><td colSpan="5" className="empty">No products.</td></tr>}</tbody></table></div></>
}

/* ---------- Sales Reports ---------- */
function Reports({ D }) {
  const [from, setFrom] = useState(istDay(Date.now() - 29 * DAY)), [to, setTo] = useState(istDay(Date.now()))
  if (!D.stores.length) return <NoStore />
  const rows = D.ords.filter(o => { const d = istDay(o.createdAt); return d >= from && d <= to })
  const paid = rows.filter(live)
  const gross = paid.reduce((t, o) => t + Number(o.total), 0), fee = paid.reduce((t, o) => t + Number(o.commission || 0), 0)
  const download = () => {
    const head = ['Order', 'Date', 'Store', 'Status', 'Payment', 'Total', 'Commission', 'Your earning']
    const body = rows.map(o => [o.id, istDay(o.createdAt), o.sn, o.status, o.paymentStatus, o.total, o.commission || 0, live(o) ? (Number(o.total) - Number(o.commission || 0)).toFixed(2) : 0])
    const csv = [head, ...body].map(l => l.map(csvCell).join(',')).join('\r\n')
    const url = URL.createObjectURL(new Blob(['\uFEFF' + csv], { type: 'text/csv;charset=utf-8' }))
    const a = document.createElement('a'); a.href = url; a.download = `sales_report_${from}_${to}.csv`; a.click(); URL.revokeObjectURL(url)
  }
  return <><Head t="📊 Sales Reports" p="Pick dates, see your earnings and download Excel (CSV)" />
    <div className="ad-card sl-tools" style={{ alignItems: 'flex-end' }}>
      <div><label style={{ fontSize: 13 }}>From</label><input type="date" value={from} max={to} onChange={e => setFrom(e.target.value)} /></div>
      <div><label style={{ fontSize: 13 }}>To</label><input type="date" value={to} min={from} onChange={e => setTo(e.target.value)} /></div>
      <button className="btn" disabled={!rows.length} onClick={download}>⬇ Download CSV</button></div>
    <div className="ad-kpis" style={{ marginTop: 18 }}>
      <Kpi tone="" icon="🛒" label="Paid sales" value={inr(gross)} /><Kpi tone="blue" icon="🏷️" label="Platform fee (10%)" value={inr(fee)} />
      <Kpi tone="green" icon="💰" label="Your earnings" value={inr(gross - fee)} /><Kpi tone="orange" icon="📦" label="Orders in range" value={num(rows.length)} /></div>
    <div className="ad-card" style={{ overflowX: 'auto' }}><table className="ad-t" style={{ minWidth: 640 }}><thead><tr><th>Order</th><th>Date</th><th>Status</th><th>Payment</th><th>Total</th><th>Fee</th><th>You get</th></tr></thead><tbody>
      {rows.map(o => <tr key={o.id}><td>#{o.id}</td><td>{fdate(o.createdAt)}</td><td><span className={'ad-st ' + o.status}>{o.status}</span></td><td>{o.paymentStatus}</td><td>{inr(o.total)}</td><td>{inr(o.commission)}</td><td>{live(o) ? inr(Number(o.total) - Number(o.commission || 0)) : '-'}</td></tr>)}
      {!rows.length && <tr><td colSpan="7" className="empty">No orders in this date range.</td></tr>}</tbody></table></div></>
}

/* ---------- Coupons (sirf dekhne ke liye) ---------- */
function Coupons() {
  const { data, error, loading } = useLoad(() => api('/api/coupons'), [])
  const rows = list(data)
  return <><Head t="🏷️ Coupons" p="Offers running on ShopEase. Customers apply them at checkout." />
    {error ? <div className="ad-card empty">Coupons are created and managed by the ShopEase admin. Ask the admin if you want a new offer for your store.</div>
      : <div className="ad-card" style={{ overflowX: 'auto' }}><table className="ad-t"><thead><tr><th>Code</th><th>Discount</th><th>Min order</th><th>Max discount</th><th>Expires</th><th>Status</th></tr></thead><tbody>
        {loading ? <tr><td colSpan="6" className="empty">Loading…</td></tr> : rows.map(c => <tr key={c.id}><td><b>{c.code}</b></td><td>{c.percent > 0 ? c.percent + '%' : inr(c.flatPaise / 100)}</td><td>{c.minPaise ? inr(c.minPaise / 100) : '-'}</td><td>{c.maxDiscountPaise ? inr(c.maxDiscountPaise / 100) : '-'}</td><td>{c.expiresOn || 'No expiry'}</td><td>{c.active ? 'Active' : 'Off'}</td></tr>)}
        {!loading && !rows.length && <tr><td colSpan="6" className="empty">No coupons yet.</td></tr>}</tbody></table></div>}</>
}

/* ---------- Reviews ---------- */
function Reviews({ revs }) {
  const avg = revs.length ? revs.reduce((t, r) => t + r.rating, 0) / revs.length : 0
  return <><Head t="⭐ Reviews" p="What customers say about your products" />
    <div className="ad-row ad-r3"><div className="ad-card"><h3>Overall rating</h3><div className="sl-big">{revs.length ? avg.toFixed(1) : '–'}</div><Stars n={Math.round(avg)} /> <small style={{ color: 'var(--mut)' }}>{num(revs.length)} reviews</small></div>
      <div className="ad-card sl-bars"><h3>Rating split</h3>{[5, 4, 3, 2, 1].map(n => { const c = revs.filter(r => r.rating === n).length; return <div className="r" key={n}><span>{n} ★</span><div className="ad-track" style={{ margin: 0 }}><i style={{ width: (revs.length ? c / revs.length * 100 : 0) + '%' }} /></div><span>{c}</span></div> })}</div></div>
    <div className="ad-card" style={{ overflowX: 'auto' }}><table className="ad-t" style={{ minWidth: 560 }}><thead><tr><th>Product</th><th>Customer</th><th>Rating</th><th>Comment</th></tr></thead><tbody>
      {revs.map(r => <tr key={r.id}><td>{r.product}</td><td>{r.name}</td><td><Stars n={r.rating} /></td><td>{r.comment}</td></tr>)}
      {!revs.length && <tr><td colSpan="4" className="empty">No reviews yet.</td></tr>}</tbody></table></div></>
}

/* ---------- Notifications ---------- */
function Notifications({ A, revs }) {
  return <><Head t="🔔 Notifications" p="Things that need your attention" />
    <div className="ad-card" style={{ marginBottom: 18 }}><h3>⏳ Orders to process</h3><p>{A.pending} order(s) are waiting for you. <Link to="/seller/orders"><b>Open orders →</b></Link></p></div>
    <div className="ad-card" style={{ marginBottom: 18 }}><h3>📉 Low stock ({A.low.length})</h3>{A.low.slice(0, 8).map(p => <div className="ad-low" key={p.id}><span>{p.title}</span>{stockPill(p.stock)}</div>)}{!A.low.length && <p>Nothing low on stock.</p>}</div>
    <div className="ad-card" style={{ marginBottom: 18 }}><h3>💬 Customer questions</h3><p>{A.msgs} question(s) are waiting for your reply. <Link to="/seller/messages"><b>Open messages →</b></Link></p></div>
    <div className="ad-card"><h3>⭐ New reviews</h3>{revs.slice(0, 5).map(r => <div className="ad-rv" key={r.id}><Stars n={r.rating} /> <b>{r.name}</b> on {r.product}<br />{r.comment}</div>)}{!revs.length && <p>No reviews yet.</p>}</div></>
}

/* ---------- Stores (purana code, bas wahi) ---------- */
function Stores({ stores, reload }) {
  const { notify } = useApp()
  const create = async e => {
    e.preventDefault(); const f = e.target
    try { await api('/api/stores', { method: 'POST', body: { name: new FormData(f).get('name') } }); notify('Store created'); f.reset(); reload() }
    catch (x) { notify(x.message, true) }
  }
  return <><Head t="🏬 My Stores" p="Create stores and customize your storefront" /><StoreSettings stores={stores} /><h2 className="h">My stores</h2>
    <form className="card row" style={{ marginBottom: 16 }} onSubmit={create}>
      <div><label>Store name</label><input name="name" required minLength={2} /></div><button className="btn" style={{ flex: '0 0 auto' }}>Create store</button></form>
    <div className="grid">{stores.map(s => <div className="card" key={s.slug}><h3>{s.name}</h3><p style={{ color: 'var(--mut)' }}>/{s.slug}</p><Link className="btn s o" to={'/store/' + s.slug}>View storefront</Link></div>)}
      {!stores.length && <div className="empty card">No stores yet. Create your first one above.</div>}</div></>
}

/* ---------- Profile ---------- */
function Profile({ prof }) {
  const { notify } = useApp(), [f, setF] = useState(null), [busy, setBusy] = useState(false), [pw, setPw] = useState(false)
  useEffect(() => { if (prof.data) setF(prof.data) }, [prof.data])
  if (prof.error && !f) return <><Head t="👤 Profile" /><div className="card empty">{prof.error}</div></>
  if (!f) return <div className="empty">Loading…</div>
  const on = k => e => setF({ ...f, [k]: e.target.value })
  const pick = async e => {
    const file = e.target.files[0]; e.target.value = ''
    if (!file) return
    setBusy(true)
    try { if (!file.type.startsWith('image/')) throw new Error('Choose an image'); const url = await upload(file); setF(x => ({ ...x, avatarUrl: url })) } catch (x) { notify(x.message, true) }
    setBusy(false)
  }
  const save = async e => {
    e.preventDefault(); setBusy(true)
    try { await api('/api/account/profile', { method: 'PATCH', body: { name: f.name, phone: f.phone || '', gender: f.gender || '', dob: f.dob || '', bio: f.bio || '', avatarUrl: f.avatarUrl || '' } }); notify('Profile saved'); prof.reload() }
    catch (x) { notify(x.message, true) }
    setBusy(false)
  }
  const changePw = async e => {
    e.preventDefault(); const form = e.target; setPw(true)
    try { await api('/api/account/password', { method: 'POST', body: Object.fromEntries(new FormData(form)) }); notify('Password changed'); form.reset() } catch (x) { notify(x.message, true) }
    setPw(false)
  }
  return <><Head t="👤 Profile" p="Your seller account information" />
    <form className="ad-card sl-form" onSubmit={save} style={{ marginBottom: 18 }}>
      <div style={{ display: 'flex', gap: 16, alignItems: 'center' }}>{f.avatarUrl ? <img className="sl-ava" src={f.avatarUrl} alt="" /> : <div className="sl-ava">{(f.name || 'S')[0].toUpperCase()}</div>}
        <div><label style={{ margin: 0 }}>Profile photo</label><input type="file" accept="image/*" disabled={busy} onChange={pick} /></div></div>
      <label>Name</label><input value={f.name || ''} onChange={on('name')} required maxLength={80} />
      <label>Email</label><input value={f.email || ''} disabled />
      <label>Mobile number</label><input value={f.phone || ''} onChange={on('phone')} inputMode="numeric" maxLength={10} placeholder="10 digit mobile number" />
      <label>Bio</label><textarea rows={3} maxLength={150} value={f.bio || ''} onChange={on('bio')} />
      <button className="btn" style={{ marginTop: 16 }} disabled={busy}>{busy ? 'Please wait…' : 'Save profile'}</button></form>
    <form className="ad-card sl-form" onSubmit={changePw}><h3>🔒 Change password</h3>
      <label>Current password</label><input type="password" name="currentPassword" required autoComplete="current-password" />
      <label>New password</label><input type="password" name="newPassword" required minLength={8} maxLength={72} autoComplete="new-password" />
      <button className="btn" style={{ marginTop: 16 }} disabled={pw}>{pw ? 'Saving…' : 'Change password'}</button></form></>
}

/* ---------- Layout: sidebar + topbar ---------- */
const NAV = [['/seller', '▦', 'Dashboard', 1], ['/seller/products', '📦', 'My Products'], ['/seller/add-product', '➕', 'Add Product'], ['/seller/orders', '🛒', 'Orders', 0, 'pending'],
  ['/seller/inventory', '🗃️', 'Inventory'], ['/seller/reports', '📊', 'Sales Reports'], ['/seller/analytics', '📈', 'Analytics'], ['/seller/payouts', '💸', 'Payouts'],
  ['/seller/messages', '💬', 'Messages', 0, 'msgs'], ['/seller/coupons', '🏷️', 'Coupons'], ['/seller/reviews', '⭐', 'Reviews'], ['/seller/stores', '🏬', 'My Stores'],
  ['/seller/settings', '⚙️', 'Store Settings'], ['/seller/profile', '👤', 'Profile'], ['/seller/notifications', '🔔', 'Notifications', 0, 'alerts']]

export default function Seller() {
  const { user, logout, dark, setDark } = useApp(), nav = useNavigate(), { pathname } = useLocation()
  const sl = useLoad(() => api('/api/stores/mine'), []), stores = list(sl.data), [sel, set] = useState('')
  const slug = sel || stores[0]?.slug || ''
  const D0 = useSellerData(stores), D = { ...D0, busy: D0.loading }
  const revs = useReviews(D.prods)
  const inbox = useLoad(() => api('/api/questions/inbox').catch(() => []), [])
  const prof = useLoad(() => api('/api/account/profile'), [])
  const [days, setDays] = useState(30), [open, setOpen] = useState(false), [coll, setColl] = useState(false), [menu, setMenu] = useState(false), [q, setQ] = useState('')
  const ref = useRef()
  useEffect(() => { setOpen(false); setMenu(false) }, [pathname])
  useEffect(() => { const k = e => { if ((e.ctrlKey || e.metaKey) && e.key.toLowerCase() === 'k') { e.preventDefault(); ref.current?.focus() } }; addEventListener('keydown', k); return () => removeEventListener('keydown', k) }, [])
  const A = {
    pending: D.ords.filter(needsAction).length,
    low: D.prods.filter(p => p.active !== false && p.stock <= 5).sort((a, b) => a.stock - b.stock),
    msgs: list(inbox.data).filter(x => !x.answer).length
  }
  const bd = { pending: A.pending, msgs: A.msgs, alerts: A.pending + A.low.length + A.msgs }
  const name = user.name || user.email || 'Seller', storeName = stores[0]?.name || name
  const avatar = prof.data?.avatarUrl
  const submit = e => { e.preventDefault(); nav('/seller/products?q=' + encodeURIComponent(q.trim())) }
  const wait = (sl.loading && !sl.data) || (stores.length > 0 && D.busy && !D.data)
  return <div className={'ad sl' + (coll ? ' coll' : '') + (open ? ' open' : '')}>
    <aside className="ad-side"><div className="ad-logo"><img src="/shopease-logo.png" alt="" />ShopEase</div>
      <div className="sl-store"><span>🏬</span><div><b>{storeName}</b>Seller Panel</div></div>
      <nav className="ad-nav">{NAV.map(([to, ico, label, end, badge]) => <NavLink key={to} to={to} end={!!end}><span className="ico">{ico}</span>{label}{badge && bd[badge] > 0 && <span className="ad-bdg">{bd[badge]}</span>}</NavLink>)}</nav>
      <div className="sl-promo"><b>👑 Grow Your Store</b>Small habits that bring more sales:<ul><li>Keep stock updated</li><li>Reply to questions fast</li><li>Ship orders on time</li></ul><Link to="/seller/add-product">Add Product →</Link></div>
      <button className="ad-out" onClick={() => logout()}>↪ Logout</button></aside>
    <div className="ad-ov" onClick={() => setOpen(false)} />
    <div className="ad-main">
      <header className="ad-top"><button className="ham" aria-label="Menu" onClick={() => innerWidth <= 860 ? setOpen(!open) : setColl(!coll)}>☰</button>
        <form className="ad-srch" onSubmit={submit}><input ref={ref} value={q} onChange={e => setQ(e.target.value)} placeholder="Search products… (Ctrl + K)" aria-label="Search products" /><small>⌕</small></form>
        <span style={{ flex: 1 }} />
        <button className="ad-ib" aria-label="Notifications" onClick={() => nav('/seller/notifications')}>🔔{bd.alerts > 0 && <span className="ad-bdg">{bd.alerts}</span>}</button>
        <button className="ad-ib" aria-label="Toggle theme" onClick={() => setDark(!dark)}>{dark ? '☀️' : '🌙'}</button>
        <div className="ad-prof"><button onClick={() => setMenu(!menu)}>{avatar ? <img className="ad-ava" src={avatar} alt="" style={{ objectFit: 'cover' }} /> : <span className="ad-ava">{name[0].toUpperCase()}</span>}<div><b>{storeName}</b><small>Seller</small></div></button>
          {menu && <div className="ad-pm"><div style={{ padding: '6px 10px', fontSize: 12, color: 'var(--mut)', wordBreak: 'break-all' }}>{user.email}</div><button onClick={() => nav('/seller/profile')}>👤 Profile</button><button onClick={() => logout()}>↪ Log out</button></div>}</div></header>
      <div className="ad-body">{wait ? <div className="empty">Loading…</div> : sl.error && !sl.data ? <div className="card empty">{sl.error} <button className="btn s" onClick={sl.reload}>Retry</button></div> : <Routes>
        <Route index element={<Dashboard D={D} A={A} revs={revs} days={days} setDays={setDays} />} />
        <Route path="products" element={<MyProducts D={D} />} />
        <Route path="add-product" element={<AddProduct D={D} slug={slug} set={set} />} />
        <Route path="orders" element={<Orders D={D} slug={slug} set={set} />} />
        <Route path="inventory" element={<Inventory D={D} />} />
        <Route path="reports" element={<Reports D={D} />} />
        <Route path="analytics" element={<Analytics stores={stores} />} />
        <Route path="payouts" element={<Payouts stores={stores} />} />
        <Route path="messages" element={<Inbox />} />
        <Route path="coupons" element={<Coupons />} />
        <Route path="reviews" element={<Reviews revs={revs} />} />
        <Route path="stores" element={<Stores stores={stores} reload={sl.reload} />} />
        <Route path="settings" element={<><Head t="⚙️ Store Settings" p="Logo, banner and about text of your storefront" />{stores.length ? <StoreSettings stores={stores} /> : <NoStore />}</>} />
        <Route path="profile" element={<Profile prof={prof} />} />
        <Route path="notifications" element={<Notifications A={A} revs={revs} />} />
        <Route path="*" element={<Navigate to="/seller" replace />} />
      </Routes>}</div></div></div>
}