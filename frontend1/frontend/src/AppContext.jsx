import { createContext, useContext, useState, useEffect, useCallback } from 'react'
import { useNavigate } from 'react-router-dom'
import { api, cartItems } from './api'
const Ctx = createContext(); export const useApp = () => useContext(Ctx)
export const roleOf = u => !u ? null : /admin/i.test(u.role || '') ? 'admin' : /merchant|seller/i.test(u.role || '') ? 'seller' : 'customer'
export const HOME = { admin: '/admin', seller: '/seller', customer: '/home' }
export function AppProvider({ children }) {
  const nav = useNavigate()
  const [user, setUser] = useState(() => JSON.parse(localStorage.getItem('user') || 'null'))
  const [cartCount, setCC] = useState(0)
  const [toast, setToast] = useState(null)
  const [dark, setDark] = useState(() => (localStorage.getItem('theme') || (matchMedia('(prefers-color-scheme: dark)').matches ? 'dark' : 'light')) === 'dark')
  const role = roleOf(user), home = HOME[role] || '/'
  useEffect(() => { document.documentElement.dataset.theme = dark ? 'dark' : 'light'; localStorage.setItem('theme', dark ? 'dark' : 'light') }, [dark])
  const notify = useCallback((msg, err) => { setToast({ msg, err }); clearTimeout(window.__t); window.__t = setTimeout(() => setToast(null), 3200) }, [])
  const refreshCart = useCallback(() => { if (role === 'customer') api('/api/cart').then(r => setCC(cartItems(r).reduce((s, i) => s + (i.qty || 0), 0))).catch(() => {}); else setCC(0) }, [role])
  useEffect(refreshCart, [refreshCart])
  const logout = useCallback(quiet => { ['token', 'user'].forEach(k => localStorage.removeItem(k)); setUser(null); setCC(0); if (!quiet) notify('Signed out'); nav('/login') }, [nav, notify])
  useEffect(() => { const f = () => logout(true); window.addEventListener('unauth', f); return () => window.removeEventListener('unauth', f) }, [logout])
  async function login(d, register) {
    if (register) await api('/api/auth/register', { method: 'POST', body: d })
    const r = await api('/api/auth/login', { method: 'POST', body: { email: d.email, password: d.password } })
    localStorage.setItem('token', r.token || r.accessToken || r.jwt)
    let u = r.user; if (!u || !u.role) u = await api('/api/auth/me')
    localStorage.setItem('user', JSON.stringify(u)); setUser(u); nav(HOME[roleOf(u)])
  }
  async function googleLogin(credential) {
    const r = await api('/api/auth/google', { method: 'POST', body: { credential } })
    localStorage.setItem('token', r.token); localStorage.setItem('user', JSON.stringify(r.user)); setUser(r.user); nav(HOME[roleOf(r.user)])
  }
  return <Ctx.Provider value={{ user, role, home, login, googleLogin, logout, cartCount, refreshCart, notify, dark, setDark }}>
    {children}<div className={'toast' + (toast ? ' show' : '') + (toast?.err ? ' err' : '')} role="status">{toast?.msg}</div></Ctx.Provider>
}
