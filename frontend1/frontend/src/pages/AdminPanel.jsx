import { useState } from 'react'
import { Routes, Route, NavLink } from 'react-router-dom'
import { api, list, inr, useLoad } from '../api'
import { useApp } from '../AppContext'
import AdminContent from './AdminContent'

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

export default function AdminPanel() {
  return <div className="wrap dash"><aside className="side"><NavLink to="/admin" end>Everything</NavLink><NavLink to="/admin/users">Users</NavLink><NavLink to="/admin/stores">Stores</NavLink><NavLink to="/admin/products">Products</NavLink><NavLink to="/admin/orders">Orders</NavLink><NavLink to="/admin/content">Categories & banners</NavLink></aside>
    <div><Routes><Route index element={<Everything />} /><Route path="users" element={<UsersP />} /><Route path="stores" element={<StoresP />} /><Route path="products" element={<ProductsP />} /><Route path="orders" element={<OrdersP />} /><Route path="content" element={<AdminContent />} /></Routes></div></div>
}