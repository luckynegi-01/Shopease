import { useEffect } from 'react'

const meta = (attr, key, value) => {
  let el = document.head.querySelector(`meta[${attr}="${key}"]`)
  if (!el) { el = document.createElement('meta'); el.setAttribute(attr, key); document.head.appendChild(el) }
  el.setAttribute('content', value)
}

/** Page ka title, description, Open Graph, canonical aur Product JSON-LD set karta hai. seo=null ho to kuch nahi karta. */
export default function useSeo(seo) {
  const key = seo ? seo.path + '|' + seo.title : ''
  useEffect(() => {
    if (!seo) return
    const prevTitle = document.title, url = location.origin + seo.path
    document.title = seo.title
    meta('name', 'description', seo.description)
    meta('property', 'og:title', seo.title); meta('property', 'og:description', seo.description)
    meta('property', 'og:type', 'product'); meta('property', 'og:url', url)
    if (seo.image) meta('property', 'og:image', seo.image)
    meta('name', 'twitter:card', seo.image ? 'summary_large_image' : 'summary')
    let link = document.head.querySelector('link[rel="canonical"]')
    if (!link) { link = document.createElement('link'); link.rel = 'canonical'; document.head.appendChild(link) }
    link.href = url
    let ld
    if (seo.jsonLd) { ld = document.createElement('script'); ld.type = 'application/ld+json'; ld.textContent = JSON.stringify(seo.jsonLd); document.head.appendChild(ld) }
    return () => { document.title = prevTitle; ld?.remove() }
  }, [key]) // eslint-disable-line react-hooks/exhaustive-deps
}
