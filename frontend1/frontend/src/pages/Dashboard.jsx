import '../dashboard.css'
import './Product.css'
import { useState, useEffect } from 'react'
import { Routes, Route, NavLink, Link, useNavigate, Navigate } from 'react-router-dom'
import { api, list, inr, cartItems, useLoad } from '../api'
import { useApp } from '../AppContext'
import OrderCard from '../components/OrderCard'
import PriceSummary from '../components/PriceSummary'
import ProductCard from '../components/ProductCard'
import { AddressPicker } from '../components/Address'
import { upload } from '../components/ProductForm'
import useWishlist from '../useWishlist'

const bought = os => os.filter(o => o.paymentStatus === 'PAID' && o.status !== 'CANCELLED')
const fmt = a => `${a.line}, ${a.city}, ${a.state} - ${a.pincode}`
const NAV = [['/dashboard', '👤', 'My Profile', true], ['/dashboard/orders', '📦', 'My Orders'], ['/dashboard/wishlist', '♡', 'Wishlist'],
  ['/dashboard/addresses', '📍', 'My Addresses'], ['/dashboard/payments', '💳', 'Payment Methods'], ['/dashboard/reviews', '☆', 'Reviews & Ratings'], ['/dashboard/help', '🎧', 'Help & Support']]

/* ---------- Sidebar + photo upload ---------- */
function Avatar({ src, name, size }) {
  return src ? <img src={src} alt="" style={size ? { width: size, height: size } : null} /> : <div className="ph">{(name || '?')[0].toUpperCase()}</div>
}
function PhotoBtn({ onUrl }) {
  const { notify } = useApp()
  const pick = async e => {
    const f = e.target.files[0]; if (!f) return
    if (!f.type.startsWith('image/')) return notify('Please choose an image', true)
    try { onUrl(await upload(f)) } catch (x) { notify(x.message, true) }
    e.target.value = ''
  }
  return <label className="pf-cam" title="Change photo">📷<input type="file" accept="image/*" onChange={pick} /></label>
}
function Side({ profile, setAvatar }) {
  const { user, logout } = useApp()
  const name = profile?.name || user.name
  return <aside className="pf-side">
    <div className="pf-user"><div className="pf-av"><Avatar src={profile?.avatarUrl} name={name} /><PhotoBtn onUrl={setAvatar} /></div>
      <b>{name}</b><small>{user.email}</small></div>
    <nav className="pf-nav">{NAV.map(([to, ic, l, end]) => <NavLink key={to} to={to} end={end}><span>{ic}</span>{l}</NavLink>)}
      <button className="out" onClick={() => logout()}><span>↪</span>Logout</button></nav>
  </aside>
}

/* ---------- My Profile ---------- */
function Profile({ profile, reload, avatar, setAvatar }) {
  const { notify } = useApp()
  const addr = useLoad(() => api('/api/account/addresses'), [])
  const [f, setF] = useState(null), [busy, setBusy] = useState(false)
  useEffect(() => { if (profile) setF({ name: profile.name || '', phone: profile.phone || '', gender: profile.gender || '', dob: profile.dob || '', bio: profile.bio || '' }) }, [profile])
  if (!f) return <div className="empty">Loading…</div>
  const set = k => e => setF({ ...f, [k]: e.target.value })
  const save = async () => {
    setBusy(true)
    try { await api('/api/account/profile', { method: 'PATCH', body: { ...f, avatarUrl: avatar || '' } }); notify('Profile saved'); reload() }
    catch (x) { notify(x.message, true) }
    setBusy(false)
  }
  const addrs = list(addr.data)
  return <>
    <div className="pf-head"><div><h1>My Profile</h1><p>Manage your account information and preferences</p></div>
      <button className="btn pf-save" disabled={busy} onClick={save}>{busy ? 'Saving…' : '💾 Save Changes'}</button></div>
    <div className="pf-cols"><div>
      <div className="pf-card"><h2>👤 Profile Information</h2>
        <div className="pf-info">
          <div className="photo"><div className="pf-av"><Avatar src={avatar} name={f.name} /><PhotoBtn onUrl={setAvatar} /></div><small>Change Photo</small></div>
          <div><label>Full Name *</label><input value={f.name} onChange={set('name')} maxLength={80} required /></div>
          <div><label>Email Address *</label><input value={profile.email} readOnly /></div>
          <div><label>Phone Number *</label><input value={f.phone} onChange={set('phone')} maxLength={10} inputMode="numeric" placeholder="10 digit mobile" /></div>
          <div><label>Gender</label><select value={f.gender} onChange={set('gender')}><option value="">Select</option><option>Male</option><option>Female</option><option>Other</option></select></div>
          <div className="full"><label>Date of Birth</label><input type="date" value={f.dob} onChange={set('dob')} max={new Date().toISOString().slice(0, 10)} /></div>
          <div className="full"><label>Bio (Optional)</label><textarea rows={3} maxLength={150} value={f.bio} onChange={set('bio')} placeholder="Tell us about yourself" /><div className="pf-count">{f.bio.length}/150</div></div>
        </div></div>
      <div className="pf-card"><h2>📍 Shipping Address</h2>
        {addrs.slice(0, 2).map(a => <AddrRow key={a.id} a={a} />)}
        {!addrs.length && <p style={{ color: 'var(--mut)' }}>No address saved yet.</p>}
        <Link to="/dashboard/addresses" className="btn s o">Manage all addresses</Link></div>
    </div>
    <div>
      <div className="pf-card"><h2>⚙️ Account Settings</h2><div className="pf-list">
        <Link to="/dashboard/password"><span>🔒 Change Password</span><span>›</span></Link>
        <Link to="/dashboard/notifications"><span>🔔 Notification Preferences</span><span>›</span></Link>
        <Link to="/dashboard/privacy"><span>🛡️ Privacy Settings</span><span>›</span></Link>
        <Link to="/dashboard/privacy#delete" className="danger"><span>🗑️ Delete Account</span><span>›</span></Link></div></div>
      <div className="pf-card"><h2>⚡ Quick Links</h2><div className="pf-list">
        <Link to="/dashboard/orders"><span>🚚 Track My Orders</span><span>›</span></Link>
        <Link to="/refund-policy"><span>↻ Return & Refund Policy</span><span>›</span></Link>
        <Link to="/dashboard/help"><span>❓ Help Center</span><span>›</span></Link>
        <Link to="/contact"><span>🎧 Contact Us</span><span>›</span></Link></div></div>
    </div></div></>
}
const AddrRow = ({ a, actions }) => <div className="pf-addr"><div className="ico">{a.label === 'Work' ? '🏢' : '🏠'}</div>
  <div className="grow"><span className="pf-chip">{a.label || 'Home'}</span>{a.isDefault && <span className="pf-chip">Default</span>}<br /><b>{a.name}</b><br />{fmt(a)}<br /><small>📞 {a.phone}</small></div>{actions}</div>

/* ---------- Addresses ---------- */
function Addresses() {
  const { notify } = useApp(), { data, reload } = useLoad(() => api('/api/account/addresses'), [])
  const [open, setOpen] = useState(false)
  const run = async (fn, msg) => { try { await fn(); notify(msg); reload(); return true } catch (x) { notify(x.message, true); return false } }
  return <><div className="pf-head"><div><h1>My Addresses</h1><p>Up to 10 saved addresses</p></div></div>
    {list(data).map(a => <AddrRow key={a.id} a={a} actions={<div style={{ display: 'flex', flexDirection: 'column', gap: 6 }}>
      {!a.isDefault && <button className="btn s o" onClick={() => run(() => api(`/api/account/addresses/${a.id}/default`, { method: 'POST' }), 'Default address set')}>Make default</button>}
      <button className="btn s d" onClick={() => run(() => api('/api/account/addresses/' + a.id, { method: 'DELETE' }), 'Address removed')}>Remove</button></div>} />)}
    {open ? <form className="pf-card" onSubmit={async e => { e.preventDefault(); const f = e.target; const b = Object.fromEntries(new FormData(f)); if (await run(() => api('/api/account/addresses', { method: 'POST', body: b }), 'Address saved')) { f.reset(); setOpen(false) } }}>
      <div className="row"><div><label>Type</label><select name="label"><option>Home</option><option>Work</option><option>Other</option></select></div>
        <div><label>Full name</label><input name="name" required maxLength={80} /></div><div><label>Mobile</label><input name="phone" required maxLength={10} /></div></div>
      <label>House, street, area</label><input name="line" required maxLength={150} />
      <div className="row"><div><label>City</label><input name="city" required maxLength={60} /></div><div><label>State</label><input name="state" required maxLength={60} /></div><div><label>PIN</label><input name="pincode" required maxLength={6} /></div></div>
      <button className="btn" style={{ marginTop: 14 }}>Save address</button> <button type="button" className="btn o" onClick={() => setOpen(false)}>Cancel</button></form>
      : <button className="pf-add" onClick={() => setOpen(true)}>⊕ Add New Address</button>}</>
}

/* ---------- Orders / Purchases / Cart ---------- */
function Orders({ title, only, empty }) {
  const { data, loading, error, reload } = useLoad(() => api('/api/orders'), []), o = only(list(data))
  const orders = list(data), purchases = bought(orders)
  return <><div className="pf-head"><div><h1>{title}</h1></div><Link className="btn s" to="/dashboard/cart">🛒 Cart</Link></div>
    {title === 'My Orders' && !loading && <div className="pf-kpis">{[['Orders', orders.length], ['Total spent', inr(purchases.reduce((s, x) => s + Number(x.total || 0), 0))],
      ['In progress', orders.filter(x => ['PENDING', 'CONFIRMED', 'SHIPPED'].includes(x.status)).length], ['Delivered', orders.filter(x => x.status === 'DELIVERED').length]]
      .map(([l, v]) => <div className="card kpi" key={l}><span>{l}</span><b>{v}</b></div>)}</div>}
    {loading ? <div className="empty">Loading…</div> : error ? <div className="empty card">{error} <button className="btn s" onClick={reload}>Retry</button></div>
      : o.length ? o.map(x => <OrderCard key={x.id} o={x} done={reload} />) : <div className="empty card">{empty}</div>}</>
}
function Cart() {
  const { notify, refreshCart } = useApp(), nav = useNavigate(), { data, loading, error, reload } = useLoad(() => api('/api/cart'), [])
  const it = cartItems(data), tot = it.reduce((s, i) => s + i.price * i.qty, 0)
  const run = async (fn, msg) => { try { await fn(); if (msg) notify(msg); reload(); refreshCart() } catch (e) { notify(e.message, true) } }
  if (loading) return <div className="empty">Loading…</div>
  if (error) return <div className="empty card">{error} <button className="btn s" onClick={reload}>Retry</button></div>
  if (!it.length) return <><div className="pf-head"><h1>Your cart</h1></div><div className="empty card">Your cart is empty. <Link to="/home#products"><b>Browse products</b></Link></div></>
  return <><div className="pf-head"><h1>Your cart</h1></div>
    <div className="tw card"><table><thead><tr><th>Item</th><th>Price</th><th>Qty</th><th>Total</th><th /></tr></thead><tbody>{it.map(i => <tr key={i.id}><td>{i.img && <img className="thumb" src={i.img} alt="" />}{i.title}</td><td>{inr(i.price)}</td>
      <td><input type="number" min="1" defaultValue={i.qty} style={{ width: 70 }} onBlur={e => +e.target.value !== i.qty && run(() => api('/api/cart', { method: 'POST', body: { productId: i.id, quantity: Math.max(1, Number(e.target.value) || 1) } }))} /></td>
      <td>{inr(i.price * i.qty)}</td><td><button className="btn s d" onClick={() => run(() => api('/api/cart/' + i.id, { method: 'DELETE' }))}>Remove</button></td></tr>)}</tbody></table></div>
    <form className="card" style={{ marginTop: 16 }} onSubmit={async e => { e.preventDefault(); const d = new FormData(e.target); try { await api('/api/orders/checkout', { method: 'POST', body: { shippingAddress: d.get('shippingAddress'), couponCode: d.get('couponCode'), paymentMethod: d.get('paymentMethod') } }); notify('Order placed!'); refreshCart(); nav('/dashboard/orders') } catch (x) { notify(x.message, true) } }}>
      <PriceSummary subtotal={tot} />
      <label><input type="radio" name="paymentMethod" value="ONLINE" defaultChecked style={{ width: 'auto' }} /> Pay online (UPI, card, netbanking)</label>
      <label><input type="radio" name="paymentMethod" value="COD" style={{ width: 'auto' }} /> Cash on Delivery (up to ₹5000 per order)</label>
      <label>Shipping address</label><AddressPicker /><button className="btn" style={{ marginTop: 14 }}>Place order</button></form></>
}

/* ---------- Wishlist ---------- */
function Wishlist() {
  const { notify, refreshCart } = useApp(), [ids, toggle] = useWishlist()
  const { data, loading } = useLoad(() => Promise.all(ids.map(id => api('/api/products/' + id).catch(() => null))), [ids.join(',')])
  const items = (data || []).filter(Boolean)
  const add = async id => { try { await api('/api/cart', { method: 'POST', body: { productId: id, quantity: 1 } }); notify('Added to cart'); refreshCart() } catch (x) { notify(x.message, true) } }
  return <><div className="pf-head"><div><h1>Wishlist</h1><p>{ids.length} saved item{ids.length === 1 ? '' : 's'}</p></div></div>
    {loading && ids.length ? <div className="empty">Loading…</div> : items.length ? <div className="pf-wish">{items.map(p => <ProductCard key={p.id} p={p} onAdd={add} onWishlist={toggle} wishlisted />)}</div>
      : <div className="empty card">Nothing saved yet. <Link to="/home#products"><b>Browse products</b></Link></div>}</>
}

/* ---------- Payments / Reviews / Help ---------- */
const Payments = () => <><div className="pf-head"><div><h1>Payment Methods</h1><p>How you can pay on ShopEase</p></div></div>
  <div className="pf-card"><div className="pf-tog"><span>📱 UPI (GPay, PhonePe, Paytm)</span><span>✓</span></div><div className="pf-tog"><span>💳 Credit / Debit cards</span><span>✓</span></div>
    <div className="pf-tog"><span>🏦 Net banking & wallets</span><span>✓</span></div><div className="pf-tog"><span>💵 Cash on Delivery (up to ₹5000)</span><span>✓</span></div>
    <p style={{ color: 'var(--mut)', fontSize: 13 }}>Payments are processed securely by Razorpay. We never store your card or UPI details.</p></div></>
function Reviews() {
  const { data, loading } = useLoad(() => api('/api/orders'), [])
  const seen = new Map(); list(data).filter(o => o.status === 'DELIVERED').forEach(o => list(o.items).forEach(i => seen.set(i.productId, i)))
  const items = [...seen.values()]
  return <><div className="pf-head"><div><h1>Reviews & Ratings</h1><p>Rate the products you received</p></div></div>
    {loading ? <div className="empty">Loading…</div> : items.length ? items.map(i => <div className="pf-addr" key={i.productId}>{i.imageUrl && <img className="thumb" src={i.imageUrl} alt="" />}
      <div className="grow"><b>{i.title}</b></div><Link className="btn s" to={'/product/' + i.productId + '#reviews'}>Write review</Link></div>)
      : <div className="empty card">Delivered products will appear here so you can review them.</div>}</>
}
const Help = () => <><div className="pf-head"><div><h1>Help & Support</h1><p>We are here to help</p></div></div>
  <div className="pf-card pf-list"><Link to="/dashboard/orders"><span>🚚 Track my order</span><span>›</span></Link><Link to="/refund-policy"><span>↻ Return & Refund Policy</span><span>›</span></Link>
    <Link to="/shipping-policy"><span>📦 Shipping Policy</span><span>›</span></Link><Link to="/terms"><span>📄 Terms</span><span>›</span></Link><Link to="/contact"><span>🎧 Contact Us</span><span>›</span></Link></div></>

/* ---------- Settings pages ---------- */
function Password() {
  const { notify } = useApp(), [busy, setBusy] = useState(false)
  const save = async e => { e.preventDefault(); const f = e.target; setBusy(true)
    try { await api('/api/account/password', { method: 'POST', body: Object.fromEntries(new FormData(f)) }); notify('Password changed'); f.reset() } catch (x) { notify(x.message, true) }
    setBusy(false) }
  return <><div className="pf-head"><div><h1>Change Password</h1></div></div><form className="pf-card" style={{ maxWidth: 460 }} onSubmit={save}>
    <label>Current password</label><input type="password" name="currentPassword" required autoComplete="current-password" />
    <label>New password</label><input type="password" name="newPassword" required minLength={8} maxLength={72} autoComplete="new-password" />
    <button className="btn" style={{ marginTop: 14 }} disabled={busy}>{busy ? 'Saving…' : 'Change password'}</button></form></>
}
function Prefs({ title, items }) {
  const { notify } = useApp(), { data, reload } = useLoad(() => api('/api/account/preferences'), [])
  if (!data) return <div className="empty">Loading…</div>
  const flip = async k => { try { await api('/api/account/preferences', { method: 'PUT', body: { ...data, [k]: !data[k] } }); reload() } catch (x) { notify(x.message, true) } }
  return <><div className="pf-head"><div><h1>{title}</h1></div></div><div className="pf-card" style={{ maxWidth: 560 }}>
    {items.map(([k, l]) => <div className="pf-tog" key={k}><span>{l}</span><input type="checkbox" checked={!!data[k]} onChange={() => flip(k)} /></div>)}</div></>
}
function Privacy() {
  const { notify, logout } = useApp(), [pw, setPw] = useState(''), [busy, setBusy] = useState(false)
  const del = async () => { if (!pw) return notify('Enter your password', true); setBusy(true)
    try { await api('/api/account', { method: 'DELETE', body: { password: pw } }); logout(true) } catch (x) { notify(x.message, true) }
    setBusy(false) }
  return <><Prefs title="Privacy Settings" items={[['showReviewName', 'Show my name on my reviews'], ['personalizedRecs', 'Personalised recommendations']]} />
    <div className="pf-card" id="delete" style={{ maxWidth: 560, borderColor: '#e11d48' }}><h2 style={{ color: '#e11d48' }}>🗑️ Delete Account</h2>
      <p style={{ fontSize: 14, color: 'var(--mut)' }}>This permanently removes your profile, addresses, wishlist and cart. Accounts with existing orders cannot be deleted.</p>
      <input type="password" placeholder="Confirm password" value={pw} onChange={e => setPw(e.target.value)} />
      <button className="btn d" style={{ marginTop: 12 }} disabled={busy} onClick={del}>{busy ? 'Deleting…' : 'Delete my account'}</button></div></>
}

/* ---------- Root ---------- */
export default function Dashboard() {
  const { data: profile, reload } = useLoad(() => api('/api/account/profile'), [])
  const [avatar, setAvatar] = useState('')
  useEffect(() => { if (profile) setAvatar(profile.avatarUrl || '') }, [profile])
  const { notify } = useApp()
  // photo turant save: Cloudinary URL milte hi profile mein store
  const pickAvatar = async url => { setAvatar(url); try { await api('/api/account/profile', { method: 'PATCH', body: { name: profile.name, phone: profile.phone || '', gender: profile.gender || '', dob: profile.dob || '', bio: profile.bio || '', avatarUrl: url } }); notify('Photo updated'); reload() } catch (x) { notify(x.message, true) } }
  return <div className="pf"><Side profile={profile ? { ...profile, avatarUrl: avatar } : null} setAvatar={pickAvatar} />
    <div className="pf-main"><Routes>
      <Route index element={<Profile profile={profile} reload={reload} avatar={avatar} setAvatar={pickAvatar} />} />
      <Route path="orders" element={<Orders title="My Orders" only={x => x} empty="No orders yet." />} />
      <Route path="purchases" element={<Orders title="My Purchases" only={bought} empty="Nothing purchased yet." />} />
      <Route path="cart" element={<Cart />} /><Route path="wishlist" element={<Wishlist />} /><Route path="addresses" element={<Addresses />} />
      <Route path="payments" element={<Payments />} /><Route path="reviews" element={<Reviews />} /><Route path="help" element={<Help />} />
      <Route path="password" element={<Password />} />
      <Route path="notifications" element={<Prefs title="Notification Preferences" items={[['emailOrders', 'Order updates by email'], ['emailOffers', 'Offers & deals by email'], ['whatsappOrders', 'Order updates on WhatsApp']]} />} />
      <Route path="privacy" element={<Privacy />} /><Route path="*" element={<Navigate to="/dashboard" replace />} /></Routes></div></div>
}