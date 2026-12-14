import { useEffect, useState } from 'react'
import { api, useLoad } from '../api'
import { useApp } from '../AppContext'
import { upload } from './ProductForm'

// Store page ke upar banner, logo aur about
export function StoreHeader({ slug }) {
  const { data: p } = useLoad(() => api(`/api/stores/${slug}/profile`), [slug])
  return <>
    {p?.bannerUrl && <img src={p.bannerUrl} alt="" style={{ width: '100%', height: 200, objectFit: 'cover', borderRadius: 12 }} />}
    {p?.logoUrl && <img src={p.logoUrl} alt="Store logo" style={{ width: 80, height: 80, objectFit: 'cover', borderRadius: '50%', marginTop: 12 }} />}
    {p?.about && <p style={{ whiteSpace: 'pre-line' }}>{p.about}</p>}
  </>
}

export function StoreSettings({ stores }) {
  const { notify } = useApp()
  const [sel, setSel] = useState(''), [form, setForm] = useState(null), [busy, setBusy] = useState(false)
  const slug = sel || stores[0]?.slug
  useEffect(() => {
    let stale = false // doosra store chunne par purana data na aaye
    setForm(null)
    if (slug) api(`/api/stores/${slug}/profile`).then(p => !stale && setForm(p)).catch(e => notify(e.message, true))
    return () => { stale = true }
  }, [slug])
  if (!slug) return null

  const pick = key => async e => {
    const file = e.target.files[0]
    if (!file) return
    setBusy(true)
    try {
      if (!file.type.startsWith('image/')) throw new Error('Choose an image')
      const url = await upload(file)
      setForm(f => ({ ...f, [key]: url }))
    } catch (x) { notify(x.message, true) }
    setBusy(false)
  }
  const save = async e => {
    e.preventDefault(); setBusy(true)
    try { await api(`/api/stores/${slug}/profile`, { method: 'PUT', body: form }); notify('Store page saved') }
    catch (x) { notify(x.message, true) }
    setBusy(false)
  }

  return <>
    <h2 className="h">Customize store page</h2>
    <select value={slug} disabled={busy} onChange={e => setSel(e.target.value)} aria-label="Store">{stores.map(s => <option key={s.slug} value={s.slug}>{s.name}</option>)}</select>
    {form && <form className="card" onSubmit={save} style={{ marginBottom: 24 }}>
      {[['logoUrl', 'Logo'], ['bannerUrl', 'Banner (wide image)']].map(([key, label]) => <div key={key}>
        <label>{label}</label>
        <input type="file" accept="image/*" disabled={busy} onChange={pick(key)} />
        {form[key] && <p><img src={form[key]} alt={label} style={{ maxHeight: 80, maxWidth: '100%' }} />{' '}
          <button type="button" className="btn s o" onClick={() => setForm({ ...form, [key]: '' })}>Remove</button></p>}
      </div>)}
      <label>About your store</label>
      <textarea rows={5} maxLength={2000} value={form.about} onChange={e => setForm({ ...form, about: e.target.value })} />
      <button className="btn" disabled={busy} style={{ marginTop: 14 }}>{busy ? 'Please wait…' : 'Save store page'}</button>
    </form>}
  </>
}
