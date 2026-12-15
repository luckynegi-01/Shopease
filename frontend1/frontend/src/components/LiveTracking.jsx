import { api, useLoad } from '../api'
import { useApp } from '../AppContext'

/** Shiprocket live tracking. Seller AWB daalta hai, customer timeline dekhta hai. */
export default function LiveTracking({ id, seller }) {
  const { notify } = useApp()
  const { data: s, reload } = useLoad(() => api(`/api/orders/${id}/shipment`), [id])
  if (!s) return null

  const save = async e => {
    e.preventDefault()
    try { await api(`/api/orders/${id}/shipment`, { method: 'PUT', body: { awb: new FormData(e.target).get('awb') } }); notify('AWB saved'); reload() }
    catch (x) { notify(x.message, true) }
  }

  return <div style={{ marginTop: 12 }}>
    {s.awb && <p style={{ margin: '0 0 6px' }}>AWB: <b>{s.awb}</b>{s.live && <> · <b>{s.live.status}</b></>}</p>}
    {s.live?.activities?.length > 0 && <ol style={{ listStyle: 'none', padding: 0, margin: 0, fontSize: 13 }}>
      {s.live.activities.slice(0, 8).map((a, i) => <li key={i} style={{ padding: '6px 0', borderLeft: '3px solid ' + (i ? '#cbd5e1' : '#0f766e'), paddingLeft: 10 }}>
        <b>{a.activity}</b><br /><small>{a.date}{a.location && a.location !== 'NA' ? ' · ' + a.location : ''}</small></li>)}
    </ol>}
    {s.awb && !s.live && s.liveEnabled && <small>Live updates will appear once the courier scans the parcel.</small>}
    {seller && <form className="row" onSubmit={save}>
      <input name="awb" placeholder="Shiprocket AWB number" defaultValue={s.awb || ''} required pattern="[A-Za-z0-9]{6,30}" maxLength={30} />
      <button className="btn s">Save AWB</button>
    </form>}
  </div>
}
