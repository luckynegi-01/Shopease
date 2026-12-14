// Sirf apni site ki files cache hoti hain. API (login, cart, orders) kabhi cache nahi hoti.
const CACHE = 'shopease-v1'

self.addEventListener('install', e => {
  e.waitUntil(caches.open(CACHE).then(c => c.add('/offline.html')).then(() => self.skipWaiting()))
})

self.addEventListener('activate', e => {
  e.waitUntil(caches.keys()
    .then(keys => Promise.all(keys.filter(k => k !== CACHE).map(k => caches.delete(k))))
    .then(() => self.clients.claim()))
})

self.addEventListener('fetch', e => {
  const { request } = e
  const url = new URL(request.url)
  if (request.method !== 'GET' || url.origin !== location.origin || url.pathname.startsWith('/api/')) return

  // Page hamesha network se, taaki naya deploy turant dikhe; internet na ho to offline page
  if (request.mode === 'navigate') {
    e.respondWith(fetch(request).catch(() => caches.match('/offline.html')))
    return
  }
  // /assets/ ki files ke naam har build mein badalte hain, isliye cache safe hai
  if (url.pathname.startsWith('/assets/')) {
    e.respondWith(caches.match(request).then(hit => hit || fetch(request).then(res => {
      const type = res.headers.get('content-type') || ''
      if (res.ok && !type.includes('text/html')) {
        const copy = res.clone()
        caches.open(CACHE).then(c => c.put(request, copy))
      }
      return res
    })))
  }
})
