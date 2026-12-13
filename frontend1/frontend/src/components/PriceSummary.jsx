import { useState } from 'react'
import { api, inr, useLoad } from '../api'

// Cart ka total: shipping aur coupon server se aata hai
export default function PriceSummary({ subtotal }) {
  const [text, setText] = useState(''), [code, setCode] = useState('')
  const { data, error } = useLoad(() => api('/api/checkout/quote?coupon=' + encodeURIComponent(code)), [code, subtotal])
  const apply = () => setCode(text.trim().toUpperCase())
  return <div style={{ marginBottom: 14 }}>
    <label>Coupon code</label>
    <div style={{ display: 'flex', gap: 8 }}>
      <input value={text} maxLength={30} onChange={e => setText(e.target.value)} onKeyDown={e => { if (e.key === 'Enter') { e.preventDefault(); apply() } }} />
      <button type="button" className="btn s o" onClick={apply}>Apply</button>
      {code && <button type="button" className="btn s o" onClick={() => { setCode(''); setText('') }}>Remove</button>}
    </div>
    <input type="hidden" name="couponCode" value={!error && data?.coupon ? data.coupon : ''} />
    {error && <p style={{ color: 'var(--bad)' }}>{error}</p>}
    {!error && data?.total !== undefined && <>
      <p>Items: {inr(data.subtotal)}<br />Shipping: {data.shipping > 0 ? inr(data.shipping) : 'Free'}
        {data.discount > 0 && <><br />Discount ({data.coupon}): −{inr(data.discount)}</>}</p>
      <h3>Total {inr(data.total)}</h3>
    </>}
  </div>
}
