import { useEffect, useRef } from 'react'
import { useApp } from '../AppContext'

const CLIENT_ID = import.meta.env.VITE_GOOGLE_CLIENT_ID
const SRC = 'https://accounts.google.com/gsi/client'

let gsi
const loadGsi = () => gsi ||= new Promise((resolve, reject) => {
  if (window.google?.accounts?.id) return resolve()
  const s = document.createElement('script')
  s.src = SRC; s.async = true; s.onload = resolve; s.onerror = () => { gsi = null; reject(new Error('Google script failed to load')) }
  document.head.appendChild(s)
})

/** "Continue with Google" button. VITE_GOOGLE_CLIENT_ID set na ho to kuch dikhata hi nahi. */
export default function GoogleButton() {
  const { googleLogin, notify, dark } = useApp()
  const box = useRef(null)

  useEffect(() => {
    if (!CLIENT_ID) return
    let dead = false
    loadGsi().then(() => {
      if (dead || !box.current) return
      window.google.accounts.id.initialize({ client_id: CLIENT_ID, callback: r => googleLogin(r.credential).catch(e => notify(e.message, true)) })
      box.current.innerHTML = ''
      window.google.accounts.id.renderButton(box.current, { theme: dark ? 'filled_black' : 'outline', size: 'large', width: 320, text: 'continue_with' })
    }).catch(() => {})
    return () => { dead = true }
  }, [dark]) // eslint-disable-line react-hooks/exhaustive-deps

  if (!CLIENT_ID) return null
  return <div style={{ marginTop: 14 }}>
    <p className="sub2" style={{ textAlign: 'center', margin: '0 0 10px' }}>or</p>
    <div ref={box} style={{ display: 'flex', justifyContent: 'center', minHeight: 44 }} />
  </div>
}
