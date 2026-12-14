// Invoice aur shipping label: browser ke print box se "Save as PDF" ya seedha print
const esc = v => String(v ?? '').replace(/[&<>"']/g, c => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' })[c])
const money = v => '₹' + Number(v || 0).toLocaleString('en-IN', { minimumFractionDigits: 2 })

function print(title, body) {
  const frame = document.createElement('iframe')
  frame.style.cssText = 'position:fixed;width:0;height:0;border:0'
  frame.onload = () => {
    frame.contentWindow.onafterprint = () => frame.remove()
    frame.contentWindow.focus()
    frame.contentWindow.print()
  }
  frame.srcdoc = `<!doctype html><meta charset="utf-8"><title>${esc(title)}</title><style>
    body{font:14px Arial,sans-serif;color:#000;margin:24px}table{width:100%;border-collapse:collapse;margin:16px 0}
    th,td{border-bottom:1px solid #999;padding:6px;text-align:left}.r{text-align:right}
    .label{border:2px solid #000;padding:20px;max-width:380px;font-size:18px;line-height:1.5}</style>${body}`
  document.body.appendChild(frame)
}

function invoice(o) {
  const rows = (o.items || []).map(i => `<tr><td>${esc(i.title)}</td><td class="r">${i.quantity}</td><td class="r">${money(i.price)}</td><td class="r">${money(i.price * i.quantity)}</td></tr>`).join('')
  print(`Invoice-${o.id}`, `<h1>Invoice #${o.id}</h1>
    <p>Sold by: ${esc(o.storeSlug)}<br>Order date: ${new Date(o.createdAt).toLocaleDateString('en-IN')}<br>Payment: ${o.paymentMethod === 'COD' ? 'Cash on Delivery' : 'Online'} (${esc(o.paymentStatus)})</p>
    <p><b>Bill to / Ship to:</b><br>${esc(o.shippingAddress)}</p>
    <table><tr><th>Item</th><th class="r">Qty</th><th class="r">Price</th><th class="r">Amount</th></tr>${rows}</table>
    <p class="r">Shipping: ${money(o.shipping)}<br>Discount: −${money(o.discount)}<br><b>Total: ${money(o.total)}</b></p>`)
}

function label(o) {
  const cod = o.paymentMethod === 'COD' && o.paymentStatus !== 'PAID'
  print(`Label-${o.id}`, `<div class="label"><b>SHIP TO</b><br>${esc(o.shippingAddress)}<hr>
    From: ${esc(o.storeSlug)}<br>Order #${o.id}<hr><b>${cod ? 'COLLECT CASH ' + money(o.total) : 'PREPAID - do not collect cash'}</b></div>`)
}

export default function PrintDocs({ o, seller }) {
  const billable = o.status !== 'CANCELLED' && (o.paymentStatus === 'PAID' || o.paymentMethod === 'COD')
  if (!billable) return null
  return <div style={{ display: 'flex', gap: 8, marginTop: 10 }}>
    <button type="button" className="btn s o" onClick={() => invoice(o)}>Invoice PDF</button>
    {seller && o.status !== 'DELIVERED' && <button type="button" className="btn s o" onClick={() => label(o)}>Shipping label</button>}
  </div>
}