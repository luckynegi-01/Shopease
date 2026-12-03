/** Forgot-password flow ke chhote helpers (UI se alag, taaki test ho sakein). */
export const digits = s => String(s || '').replace(/\D/g, '').slice(0, 6)

export function maskEmail(email) {
  const [user = '', domain = ''] = String(email || '').split('@')
  if (!domain) return email || ''
  return user.slice(0, 1) + '*'.repeat(Math.max(1, Math.min(user.length - 1, 5))) + '@' + domain
}

export function strength(p = '') {
  let s = 0
  if (p.length >= 8) s++
  if (p.length >= 12) s++
  if (/[a-z]/.test(p) && /[A-Z]/.test(p)) s++
  if (/\d/.test(p)) s++
  if (/[^A-Za-z0-9]/.test(p)) s++
  const score = Math.min(4, Math.max(p ? 1 : 0, s - 1))
  return { score, label: ['', 'Weak', 'Fair', 'Good', 'Strong'][score] }
}

const get = k => { try { return sessionStorage.getItem(k) || '' } catch { return '' } }
const set = (k, v) => { try { v ? sessionStorage.setItem(k, v) : sessionStorage.removeItem(k) } catch { /* private mode */ } }
/** Refresh ke baad bhi flow chalta rahe, isliye sessionStorage (tab band hote hi saaf). */
export const flow = {
  email: () => get('fp_email'), setEmail: v => set('fp_email', v),
  token: () => get('fp_token'), setToken: v => set('fp_token', v),
  markSent: () => set('fp_sent', String(Date.now())),
  cooldown: (gap = 60) => Math.max(0, gap - Math.floor((Date.now() - Number(get('fp_sent') || 0)) / 1000)),
  clear: () => { set('fp_email', ''); set('fp_token', ''); set('fp_sent', '') }
}
