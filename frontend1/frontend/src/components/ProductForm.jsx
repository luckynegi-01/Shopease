import { categories } from '../categories'
const F = ({ l, n, p, area, ...x }) => <div><label>{l}</label>{area ? <textarea name={n} rows={3} defaultValue={p?.[n] ?? ''} {...x} /> : <input name={n} defaultValue={p?.[n] ?? ''} {...x} />}</div>

export default function ProductForm({ p, onSave, onCancel }) {
  const submit = async e => {
    e.preventDefault(); const f = e.target, d = Object.fromEntries(new FormData(f))
    const pics = d.images.split('\n').map(s => s.trim()).filter(Boolean)
    d.images = pics.join('\n'); d.imageUrl = pics[0] || p?.imageUrl || ''
    d.price = +d.price; d.stock = +d.stock; d.mrp = +d.mrp || 0
    if (await onSave(d) && !p) f.reset()
  }
  return <form key={p?.id || 'new'} className="card" style={{ marginBottom: 16 }} onSubmit={submit}>
    <div className="row"><F l="Title" n="title" p={p} required /><F l="Brand" n="brand" p={p} /><div><label>Category</label><select name="category" defaultValue={p?.category || ''}><option value="">Auto</option>{categories.map(c => <option key={c.name}>{c.name}</option>)}</select></div></div>
    <div className="row"><F l="Selling price (₹)" n="price" p={p} type="number" step="0.01" min="0" required /><F l="MRP (₹)" n="mrp" p={p} type="number" step="0.01" min="0" /><F l="Stock" n="stock" p={p} type="number" min="0" required /></div>
    <F l="Photo URLs (one per line, first is the main photo)" n="images" p={{ images: p?.images || p?.imageUrl }} area />
    <F l="Description" n="description" p={p} area maxLength={2000} />
    <F l="Features (one per line)" n="features" p={p} area />
    <F l="Specifications (one per line, Name: Value)" n="specs" p={p} area />
    <div className="row"><F l="Delivery info" n="delivery" p={p} maxLength={250} /><F l="Return / warranty" n="returnPolicy" p={p} maxLength={250} /></div>
    <button className="btn">{p ? 'Save changes' : 'Add product'}</button> {p && <button type="button" className="btn o" onClick={onCancel}>Cancel</button>}
  </form>
}
