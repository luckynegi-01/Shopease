import { useState } from 'react'
import { api } from '../api'
import { categories } from '../categories'

const COLUMNS = ['title', 'price', 'stock', 'category', 'brand', 'mrp', 'description', 'images']
const MAX_ROWS = 200

// Quotes, comma aur cell ke andar nayi line sambhalne wala chhota CSV reader
function parseCsv(text) {
  const rows = [[]]
  let value = '', quoted = false
  const src = text.replace(/^\uFEFF/, '')
  for (let i = 0; i < src.length; i++) {
    const c = src[i]
    if (quoted) {
      if (c === '"' && src[i + 1] === '"') { value += '"'; i++ }
      else if (c === '"') quoted = false
      else value += c
    } else if (c === '"') quoted = true
    else if (c === ',') { rows.at(-1).push(value); value = '' }
    else if (c === '\n') { rows.at(-1).push(value); value = ''; rows.push([]) }
    else if (c !== '\r') value += c
  }
  rows.at(-1).push(value)
  return rows.filter(r => r.some(v => v.trim()))
}

function toProduct(head, row) {
  const d = Object.fromEntries(head.map((h, i) => [h, (row[i] || '').trim()]))
  const price = Number(d.price), stock = Number(d.stock || 0), mrp = Number(d.mrp || 0)
  if (!d.title) return { error: 'title is empty' }
  if (!d.price || !(price > 0)) return { error: 'price must be a number above 0' }
  if (!Number.isInteger(stock) || stock < 0) return { error: 'stock must be 0 or a whole number' }
  if (!(mrp >= 0)) return { error: 'mrp must be a number' }
  if (d.category && !categories.some(c => c.name === d.category)) return { error: 'unknown category: ' + d.category }
  const images = (d.images || '').split('|').map(u => u.trim()).filter(Boolean)
  if (images.some(u => !u.startsWith('https://'))) return { error: 'image links must start with https://' }
  return { body: { title: d.title, price, stock, category: d.category, brand: d.brand, mrp: mrp || undefined,
    description: d.description, imageUrl: images[0] || '', images: images.join('\n') } }
}

export default function BulkUpload({ slug, onDone }) {
  const [busy, setBusy] = useState(false), [report, setReport] = useState(null)
  const template = 'data:text/csv;charset=utf-8,' + encodeURIComponent(COLUMNS.join(',') + '\nCotton T-Shirt,299,25,Fashion,,499,Soft cotton,\n')

  const run = async e => {
    const input = e.target, file = input.files[0]
    if (!file) return
    setBusy(true); setReport(null)
    try {
      const [head = [], ...rows] = parseCsv(await file.text())
      const names = head.map(h => h.trim().toLowerCase())
      if (!names.includes('title') || !names.includes('price')) throw new Error('The first row must have title and price columns')
      if (rows.length > MAX_ROWS) throw new Error(`Upload up to ${MAX_ROWS} products at a time`)
      const items = rows.map(r => toProduct(names, r))
      const bad = items.flatMap((x, i) => x.error ? [`Row ${i + 2}: ${x.error}`] : [])
      // Ek bhi galti ho to kuch upload nahi hota, taaki aadhi file na chadhe
      if (bad.length) return setReport({ title: 'Nothing uploaded. Fix these rows:', lines: bad })
      let added = 0
      const failed = []
      for (const [i, item] of items.entries()) {
        try { await api(`/api/stores/${slug}/products`, { method: 'POST', body: item.body }); added++ }
        catch (x) { failed.push(`Row ${i + 2}: ${x.message}`) }
        setReport({ title: `${added} of ${items.length} added`, lines: failed })
      }
      onDone()
    } catch (x) { setReport({ title: x.message, lines: [] }) }
    finally { setBusy(false); input.value = '' }
  }

  return <div className="card" style={{ margin: '16px 0' }}>
    <h3>Bulk upload (CSV)</h3>
    <p><a href={template} download="products_template.csv">Download template</a>. Separate multiple image links with |</p>
    <input type="file" accept=".csv,text/csv" disabled={busy || !slug} onChange={run} aria-label="CSV file" />
    {busy && <p>Uploading. Keep this page open.</p>}
    {report && <div role="status"><p><b>{report.title}</b></p>{report.lines.map(l => <p key={l} style={{ margin: 2 }}>{l}</p>)}</div>}
  </div>
}
