import { useState } from 'react'
import { categories } from '../categories'
import { AddVariant } from './Variants'
const CLOUD = import.meta.env.VITE_CLOUDINARY_CLOUD
const PRESET = import.meta.env.VITE_CLOUDINARY_PRESET

const isVideo = url => url.includes('/video/upload/')

export async function upload(file) {
  const type = file.type.startsWith('video/') ? 'video' : 'image'
  if (file.size > (type === 'video' ? 50 : 10) * 1024 * 1024) throw new Error('Max size: image 10 MB, video 50 MB')
  if (!CLOUD || !PRESET) throw new Error('Cloudinary settings missing')
  const body = new FormData()
  body.append('file', file)
  body.append('upload_preset', PRESET)
  const r = await fetch(`https://api.cloudinary.com/v1_1/${CLOUD}/${type}/upload`, { method: 'POST', body })
  const j = await r.json()
  if (!r.ok) throw new Error(j.error?.message || 'Upload failed')
  return j.secure_url
}

const F = ({ l, n, p, area, ...x }) => <div><label>{l}</label>{area ? <textarea name={n} rows={3} defaultValue={p?.[n] ?? ''} {...x} /> : <input name={n} defaultValue={p?.[n] ?? ''} {...x} />}</div>

export default function ProductForm({ p, onSave, onCancel }) {
  const [pics, setPics] = useState(() => (p?.images || p?.imageUrl || '').split('\n').filter(Boolean))
  const [busy, setBusy] = useState(false), [err, setErr] = useState('')
  const pick = async e => {
    const input = e.target, files = [...input.files]
    setBusy(true); setErr('')
    try { for (const file of files) { const url = await upload(file); setPics(a => [...a, url]) } }
    catch (x) { setErr(x.message) }
    setBusy(false); input.value = ''
  }
  const submit = async e => {
    e.preventDefault(); const f = e.target, d = Object.fromEntries(new FormData(f))
    // pehli entry hamesha photo ho, taaki product card mein video na aaye
    const photos = pics.filter(u => !isVideo(u))
    d.images = [...photos, ...pics.filter(isVideo)].join('\n'); d.imageUrl = photos[0] || ''
    d.price = +d.price; d.stock = +d.stock; d.mrp = +d.mrp || 0
    if (await onSave(d) && !p) { f.reset(); setPics([]) }
  }
  return <form key={p?.id || 'new'} className="card" style={{ marginBottom: 16 }} onSubmit={submit}>
    <div className="row"><F l="Title" n="title" p={p} required /><F l="Brand" n="brand" p={p} /><div><label>Category</label><select name="category" defaultValue={p?.category || ''}><option value="">Auto</option>{categories.map(c => <option key={c.name}>{c.name}</option>)}</select></div></div>
    <div className="row"><F l="Selling price (₹)" n="price" p={p} type="number" step="0.01" min="0" required /><F l="MRP (₹)" n="mrp" p={p} type="number" step="0.01" min="0" /><F l="Stock" n="stock" p={p} type="number" min="0" required /></div>
    <div>
      <label>Product photos and video (the first photo is the main one)</label>
      <input type="file" accept="image/*,video/mp4,video/webm" multiple onChange={pick} disabled={busy} />
      {busy && <p>Uploading…</p>}{err && <p style={{ color: 'var(--bad)' }}>{err}</p>}
      <div style={{ display: 'flex', flexWrap: 'wrap', gap: 10, margin: '10px 0' }}>
        {pics.map((url, i) => <div key={url + i} style={{ textAlign: 'center' }}>
          {isVideo(url)
            ? <video src={url} muted style={{ width: 90, height: 90, objectFit: 'cover', borderRadius: 8, display: 'block' }} />
            : <img src={url} alt="" style={{ width: 90, height: 90, objectFit: 'cover', borderRadius: 8, display: 'block' }} />}
          {isVideo(url) ? <small>Video</small> : i === 0 ? <small>Main</small> : <button type="button" className="btn s o" onClick={() => setPics([url, ...pics.filter((_, j) => j !== i)])}>Main</button>}
          <button type="button" className="btn s d" onClick={() => setPics(pics.filter((_, j) => j !== i))}>✕</button>
        </div>)}
      </div>
    </div>
    {p && <AddVariant id={p.id} />}
    <F l="Description" n="description" p={p} area maxLength={2000} />
    <F l="Features (one per line)" n="features" p={p} area />
    <F l="Specifications (one per line, Name: Value)" n="specs" p={p} area />
    <div className="row"><F l="Delivery info" n="delivery" p={p} maxLength={250} /><F l="Return / warranty" n="returnPolicy" p={p} maxLength={250} /></div>
    <button className="btn" disabled={busy}>{p ? 'Save changes' : 'Add product'}</button> {p && <button type="button" className="btn o" onClick={onCancel}>Cancel</button>}
  </form>
}