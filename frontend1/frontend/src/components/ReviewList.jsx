import { useState } from 'react'
import { api, list, useLoad } from '../api'
import { useApp } from '../AppContext'
import { upload } from './ProductForm'

export default function ReviewList({ productId, reviews }) {
  const { user, notify } = useApp()
  const extras = useLoad(() => api(`/api/products/${productId}/review-extras`), [productId, reviews.length])
  const [busy, setBusy] = useState(false)
  const byId = Object.fromEntries(list(extras.data).map(e => [e.reviewId, e]))
  const run = async fn => {
    setBusy(true)
    try { await fn(); extras.reload() } catch (x) { notify(x.message, true) }
    setBusy(false)
  }
  const addPhotos = e => {
    const input = e.target, files = [...input.files].slice(0, 4)
    run(async () => {
      if (files.some(f => !f.type.startsWith('image/'))) throw new Error('Only images are allowed')
      const photos = []
      for (const f of files) photos.push(await upload(f))
      await api(`/api/products/${productId}/review-photos`, { method: 'PUT', body: { photos } })
      notify('Photos added')
    }).then(() => { input.value = '' })
  }
  return reviews.map(r => {
    const x = byId[r.id]
    return <div key={r.id} style={{ marginBottom: 16 }}>
      <p style={{ margin: 0 }}><b>{r.name}</b> {'★'.repeat(r.rating)}<br />{r.comment}</p>
      <div style={{ display: 'flex', flexWrap: 'wrap', gap: 8, margin: '6px 0' }}>
        {x?.photos.map(url => <a key={url} href={url} target="_blank" rel="noreferrer">
          <img src={url} alt={`Photo by ${r.name}`} style={{ width: 80, height: 80, objectFit: 'cover', borderRadius: 8 }} /></a>)}
      </div>
      {x?.mine ? <label>{busy ? 'Uploading…' : 'Add photos (up to 4)'} <input type="file" accept="image/*" multiple disabled={busy} onChange={addPhotos} /></label>
        : x && <button type="button" className={'btn s' + (x.voted ? '' : ' o')} disabled={busy}
          onClick={() => user ? run(() => api(`/api/reviews/${r.id}/helpful`, { method: 'POST' })) : notify('Please sign in to vote', true)}>
          👍 Helpful ({x.helpful})</button>}
    </div>
  })
}
