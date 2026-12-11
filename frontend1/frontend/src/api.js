import { useState, useEffect, useCallback } from 'react'
export const base = () => localStorage.getItem('api') || import.meta.env.VITE_API_URL || 'http://localhost:8080'
export async function api(p, { method = 'GET', body } = {}) {
  const h = { 'Content-Type': 'application/json' }
  const t = localStorage.getItem('token'); if (t) h.Authorization = 'Bearer ' + t
  let r
  try { r = await fetch(base() + p, { method, headers: h, body: body ? JSON.stringify(body) : undefined }) }
  catch { throw new Error('Cannot reach backend at ' + base() + '. Is it running and is CORS allowed?') }
  const x = await r.text(); let j = {}; try { j = x ? JSON.parse(x) : {} } catch {}
  if (r.status === 401 && t) window.dispatchEvent(new Event('unauth'))
  if (!r.ok) throw new Error(j.message || j.error || `Request failed (${r.status})`)
  return j
}
export const list = r => Array.isArray(r) ? r : (r && (r.content || r.items || r.products || r.orders || r.stores)) || []
export const inr = n => '₹' + Number(n || 0).toLocaleString('en-IN', { maximumFractionDigits: 2 })
export const cartItems = r => list(r?.items ? r.items : r).map(i => ({ id: i.productId ?? i.product?.id ?? i.id, title: i.title ?? i.productTitle ?? i.product?.title, price: i.price ?? i.unitPrice ?? i.product?.price, qty: i.quantity ?? i.qty, img: i.imageUrl }))
export function useLoad(fn, deps = []) {
  const [data, setD] = useState(null), [loading, setL] = useState(true), [error, setE] = useState('')
  const run = useCallback(() => { setL(true); fn().then(x => { setD(x); setE('') }).catch(x => setE(x.message)).finally(() => setL(false)) }, deps)
  useEffect(run, [run])
  return { data, loading, error, reload: run }
}
