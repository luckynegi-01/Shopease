import './Product.css'
import { Routes, Route, NavLink, useNavigate, Link } from 'react-router-dom'
import { api, list, inr, cartItems, useLoad } from '../api'
import { useApp } from '../AppContext'
import OrderCard from '../components/OrderCard'
import PriceSummary from '../components/PriceSummary'
import { AddressPicker } from '../components/Address'
const bought = os => os.filter(o => o.paymentStatus === 'PAID' && o.status !== 'CANCELLED')
const amt = o => Number(o.total ?? o.totalAmount ?? 0)
function Overview() {
  const { user } = useApp(), c = useLoad(() => api('/api/cart'), []), o = useLoad(() => api('/api/orders'), [])
  const items = cartItems(c.data), orders = list(o.data), purchases = bought(orders)
  const cartTotal = items.reduce((s, i) => s + i.price * i.qty, 0)
  const k = [['In cart', items.reduce((s, i) => s + i.qty, 0)], ['Orders', orders.length], ['Purchases', purchases.length], ['Total spent', inr(purchases.reduce((s, x) => s + amt(x), 0))], ['In progress', orders.filter(x => ['PENDING', 'CONFIRMED', 'SHIPPED'].includes(x.status)).length], ['Delivered', orders.filter(x => x.status === 'DELIVERED').length]]
  return <><h2 className="h">Hi {user.name || 'there'} 👋</h2>
    <div className="grid">{k.map(([l, v]) => <div className="card kpi" key={l}><span>{l}</span><b>{v}</b></div>)}</div>
    <div className="bar" style={{ margin: '28px 0 12px' }}><h3 style={{ margin: 0 }}>Your cart</h3><Link className="btn s" to="/dashboard/cart">Open cart</Link></div>
    {c.loading ? <div className="empty card">Loading cart…</div>
      : c.error ? <div className="empty card">{c.error}</div>
        : items.length ? <div className="card tw"><table><tbody>{items.map(i => <tr key={i.id}><td>{i.img && <img className="thumb" src={i.img} alt="" />}{i.title}</td><td>{inr(i.price)} × {i.qty}</td><td>{inr(i.price * i.qty)}</td></tr>)}<tr><td colSpan="2"><b>Total</b></td><td><b>{inr(cartTotal)}</b></td></tr></tbody></table></div>
          : <div className="empty card">Cart is empty. <Link to="/home#products"><b>Browse products</b></Link></div>}
    <div className="bar" style={{ margin: '28px 0 12px' }}><h3 style={{ margin: 0 }}>Recent orders</h3><Link className="btn s o" to="/dashboard/orders">All orders</Link></div>
    {o.loading ? <div className="empty card">Loading orders…</div>
      : o.error ? <div className="empty card">{o.error}</div>
        : <>{orders.slice(0, 3).map(x => <OrderCard key={x.id} o={x} done={o.reload} />)}{!orders.length && <div className="empty card">No orders yet.</div>}</>}</>
}
function Cart() {
  const { notify, refreshCart } = useApp(), nav = useNavigate(), { data, loading, error, reload } = useLoad(() => api('/api/cart'), [])
  const it = cartItems(data), tot = it.reduce((s, i) => s + i.price * i.qty, 0)
  const run = async (fn, msg) => { try { await fn(); if (msg) notify(msg); reload(); refreshCart() } catch (e) { notify(e.message, true) } }
  if (loading) return <div className="empty">Loading…</div>
  if (error) return <div className="empty card">{error} <button className="btn s" onClick={reload}>Retry</button></div>
  if (!it.length) return <><h2 className="h">Your cart</h2><div className="empty card">Your cart is empty. <Link to="/home#products"><b>Browse products</b></Link></div></>
  return <><h2 className="h">Your cart</h2>
    <div className="tw card"><table><thead><tr><th>Item</th><th>Price</th><th>Qty</th><th>Total</th><th /></tr></thead><tbody>{it.map(i => <tr key={i.id}><td>{i.img && <img className="thumb" src={i.img} alt="" />}{i.title}</td><td>{inr(i.price)}</td>
      <td><input type="number" min="1" defaultValue={i.qty} style={{ width: 70 }} onBlur={e => +e.target.value !== i.qty && run(() => api('/api/cart', { method: 'POST', body: { productId: i.id, quantity: Math.max(1, Number(e.target.value) || 1) } }))} /></td>
      <td>{inr(i.price * i.qty)}</td><td><button className="btn s d" onClick={() => run(() => api('/api/cart/' + i.id, { method: 'DELETE' }))}>Remove</button></td></tr>)}</tbody></table></div>
    <form className="card" style={{ marginTop: 16 }} onSubmit={async e => { e.preventDefault(); try { await api('/api/orders/checkout', { method: 'POST', body: { shippingAddress: new FormData(e.target).get('shippingAddress'), couponCode: new FormData(e.target).get('couponCode'), paymentMethod: new FormData(e.target).get('paymentMethod') } }); notify('Order placed!'); refreshCart(); nav('/dashboard/orders') } catch (x) { notify(x.message, true) } }}>
      <PriceSummary subtotal={tot} />
      <label><input type="radio" name="paymentMethod" value="ONLINE" defaultChecked style={{ width: 'auto' }} /> Pay online (UPI, card, netbanking)</label>
      <label><input type="radio" name="paymentMethod" value="COD" style={{ width: 'auto' }} /> Cash on Delivery (up to ₹5000 per order)</label><label>Shipping address</label><AddressPicker /><button className="btn" style={{ marginTop: 14 }}>Place order</button></form></>
}
function Orders({ title, only, empty }) {
  const { data, loading, error, reload } = useLoad(() => api('/api/orders'), []), o = only(list(data))
  return <><h2 className="h">{title}</h2>{loading ? <div className="empty">Loading…</div> : error ? <div className="empty card">{error} <button className="btn s" onClick={reload}>Retry</button></div> : o.length ? o.map(x => <OrderCard key={x.id} o={x} done={reload} />) : <div className="empty card">{empty}</div>}</>
}
export default function Dashboard() {
  return <div className="wrap dash"><aside className="side"><NavLink to="/dashboard" end>Overview</NavLink><NavLink to="/dashboard/cart">Cart</NavLink><NavLink to="/dashboard/orders">Orders</NavLink><NavLink to="/dashboard/purchases">Purchases</NavLink><NavLink to="/home#products">Shop more</NavLink><NavLink to="/account">Password</NavLink></aside>
    <div><Routes><Route index element={<Overview />} /><Route path="cart" element={<Cart />} />
      <Route path="orders" element={<Orders title="All my orders" only={x => x} empty="No orders yet." />} />
      <Route path="purchases" element={<Orders title="My purchases" only={bought} empty="Nothing purchased yet. Orders appear here once they are paid." />} /></Routes></div></div>
}
