import { Link } from 'react-router-dom'
import { api, list, useLoad } from '../api'

export default function Banners() {
  const { data } = useLoad(() => api('/api/banners'), [])
  const items = list(data).filter(b => b.active)
  if (!items.length) return null
  return <div style={{ display: 'flex', gap: 12, overflowX: 'auto', scrollSnapType: 'x mandatory', marginBottom: 14 }}>
    {items.map(b => {
      const img = <img src={b.imageUrl} alt={b.title} style={{ width: '100%', height: 180, objectFit: 'cover', borderRadius: 12 }} />
      const box = { flex: items.length > 1 ? '0 0 85%' : '0 0 100%', scrollSnapAlign: 'start' }
      return !b.linkUrl ? <div key={b.id} style={box}>{img}</div>
        : b.linkUrl.startsWith('/') ? <Link key={b.id} style={box} to={b.linkUrl}>{img}</Link>
          : <a key={b.id} style={box} href={b.linkUrl} target="_blank" rel="noreferrer">{img}</a>
    })}
  </div>
}
