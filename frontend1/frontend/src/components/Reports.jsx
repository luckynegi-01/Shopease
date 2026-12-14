import { useState } from 'react'
import { api, inr, list } from '../api'
import { useApp } from '../AppContext'

const SUMS = [['sale', 'Sales'], ['commission', 'Commission'], ['refunded', 'Refunded'], ['refundDue', 'Refund due']]
// Excel formula injection se bachav: =, +, @ (ya text mein -) se shuru hone wale cell ko text banao
const cell = v => {
  let s = String(v ?? '')
  if (typeof v === 'string' && /^[=+\-@\t\r]/.test(s)) s = "'" + s
  return `"${s.replace(/"/g, '""')}"`
}

export default function Reports() {
  const { notify } = useApp()
  const [rows, setRows] = useState(null), [range, setRange] = useState(null)
  const load = async e => {
    e.preventDefault()
    const q = Object.fromEntries(new FormData(e.target))
    try { setRows(list(await api('/api/admin/reports?' + new URLSearchParams(q)))); setRange(q) }
    catch (x) { notify(x.message, true) }
  }
  const download = () => {
    const keys = Object.keys(rows[0])
    const csv = [keys, ...rows.map(r => keys.map(k => r[k]))].map(line => line.map(cell).join(',')).join('\r\n')
    const url = URL.createObjectURL(new Blob(['\uFEFF' + csv], { type: 'text/csv;charset=utf-8' }))
    const a = document.createElement('a')
    a.href = url; a.download = `report_${range.from}_${range.to}.csv`; a.click()
    URL.revokeObjectURL(url)
  }
  return <>
    <h2 className="h" style={{ marginTop: 28 }}>Reports</h2>
    <form className="card row" onSubmit={load}>
      <input type="date" name="from" required aria-label="From date" />
      <input type="date" name="to" required aria-label="To date" />
      <button className="btn">Show report</button>
    </form>
    {rows && <div className="card">
      {SUMS.map(([k, label]) => <p key={k}>{label}: <b>{inr(rows.reduce((t, r) => t + Math.round(r[k] * 100), 0) / 100)}</b></p>)}
      <p>{rows.length} orders</p>
      <button className="btn s" disabled={!rows.length} onClick={download}>Download CSV (opens in Excel)</button>
    </div>}
  </>
}
