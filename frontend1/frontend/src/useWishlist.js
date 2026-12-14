import { useEffect, useState } from 'react'
import { api } from './api'
import { useApp } from './AppContext'

const OLD_KEY = 'shopease-wishlist' // pehle wishlist sirf browser mein thi

export default function useWishlist() {
  const { notify } = useApp()
  const [ids, setIds] = useState([])

  useEffect(() => {
    const load = async () => {
      let old = []
      try { old = JSON.parse(localStorage.getItem(OLD_KEY) || '[]').map(Number).filter(Boolean).slice(0, 200) } catch {}
      const saved = old.length
        ? await api('/api/wishlist/merge', { method: 'POST', body: { ids: old } })
        : await api('/api/wishlist')
      if (old.length) localStorage.removeItem(OLD_KEY)
      setIds(saved.map(String))
    }
    load().catch(e => notify(e.message, true))
  }, [])

  const toggle = async id => {
    const has = ids.includes(String(id))
    try {
      const saved = await api('/api/wishlist/' + id, { method: has ? 'DELETE' : 'PUT' })
      setIds(saved.map(String))
      notify(has ? 'Removed from wishlist' : 'Added to wishlist')
    } catch (e) { notify(e.message, true) }
  }

  return [ids, toggle]
}
