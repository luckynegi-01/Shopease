import { useState } from 'react'
import { Link } from 'react-router-dom'
import { api, list, useLoad } from '../api'
import { useApp } from '../AppContext'

function useSend(reload) {
  const { notify } = useApp()
  const [busy, setBusy] = useState(false)
  return [busy, async (url, method, body, message, form) => {
    setBusy(true)
    try { await api(url, { method, body }); notify(message); form.reset(); reload() }
    catch (x) { notify(x.message, true) }
    setBusy(false)
  }]
}

function Thread({ q }) {
  return <p style={{ margin: '0 0 6px', whiteSpace: 'pre-line' }}><b>Q:</b> {q.question}<br />
    <b>A:</b> {q.answer || <i>Waiting for the seller to reply</i>}</p>
}

function Ask({ productId }) {
  const { data, reload } = useLoad(() => api('/api/questions/mine'), [productId])
  const [busy, send] = useSend(reload)
  return <div style={{ margin: '14px 0' }}>
    <form onSubmit={e => { e.preventDefault(); send('/api/questions', 'POST', { productId, question: new FormData(e.target).get('question') }, 'Question sent', e.target) }}>
      <label>Ask the seller</label>
      <textarea name="question" required maxLength={500} rows={2} />
      <button className="btn s" disabled={busy}>Send question</button>
    </form>
    {list(data).filter(q => q.productId === productId).map(q => <Thread key={q.id} q={q} />)}
  </div>
}

export function AskSeller({ productId }) {
  const { user } = useApp()
  return user ? <Ask productId={productId} /> : <p><Link to="/login">Sign in</Link> to ask the seller a question.</p>
}

export function Inbox() {
  const { data, error, reload } = useLoad(() => api('/api/questions/inbox'), [])
  const [busy, send] = useSend(reload)
  const rows = list(data)
  return <>
    <h2 className="h">Customer messages</h2>
    {error && <p>{error}</p>}
    {!error && !rows.length && <div className="empty card">No questions yet.</div>}
    {rows.map(q => <div key={q.id} className="card" style={{ marginBottom: 10 }}>
      <Link to={`/product/${q.productId}`}>{q.productTitle}</Link>
      <Thread q={q} />
      {!q.answer && <form onSubmit={e => { e.preventDefault(); send(`/api/questions/${q.id}/answer`, 'PUT', { answer: new FormData(e.target).get('answer') }, 'Reply sent', e.target) }}>
        <textarea name="answer" required maxLength={1000} rows={2} aria-label="Reply" />
        <button className="btn s" disabled={busy}>Reply</button>
      </form>}
    </div>)}
  </>
}
