import { useState } from 'react'
import { Link } from 'react-router-dom'
import { api, inr, list, useLoad } from '../api'
import { useApp } from '../AppContext'

export default function VariantPicker({ id }) {
  const { data } = useLoad(() => api(`/api/products/${id}/variants`), [id])
  const items = list(data)
  if (!items.length) return null
  return <div style={{ display: 'flex', flexWrap: 'wrap', gap: 8, margin: '10px 0' }}>
    {items.map(v => <Link key={v.productId} reloadDocument to={`/product/${v.productId}`}
      className={'btn s' + (v.productId === id ? '' : ' o')} style={{ opacity: v.stock ? 1 : 0.5 }}>
      {v.label} · {inr(v.price)}{!v.stock && ' (out of stock)'}</Link>)}
  </div>
}

export function AddVariant({ id }) {
  const { notify } = useApp()
  const empty = { baseLabel: '', label: '', price: '', stock: '' }
  const [v, setV] = useState(empty), [busy, setBusy] = useState(false), [version, setVersion] = useState(0)
  const field = (name, placeholder, type = 'text') => <input type={type} min="0" maxLength={60} placeholder={placeholder}
    aria-label={placeholder} value={v[name]} onChange={e => setV({ ...v, [name]: e.target.value })} />
  const add = async () => {
    if (!v.label.trim() || v.price === '' || v.stock === '') return notify('Enter label, price and stock', true)
    setBusy(true)
    try {
      await api(`/api/products/${id}/variants`, { method: 'POST', body: { ...v, price: +v.price, stock: +v.stock } })
      notify('Variant added. Reload to see it in your list.'); setV(empty); setVersion(version + 1)
    } catch (e) { notify(e.message, true) }
    setBusy(false)
  }
  return <div style={{ margin: '12px 0' }}>
    <label>Variants (size / color)</label>
    <VariantPicker key={version} id={id} />
    <div className="row">{field('baseLabel', 'Current product label (first time only)')}{field('label', 'New variant, e.g. L / Blue')}{field('price', 'Price ₹', 'number')}{field('stock', 'Stock', 'number')}</div>
    <button type="button" className="btn s o" disabled={busy} onClick={add}>Add variant</button>
  </div>
}
