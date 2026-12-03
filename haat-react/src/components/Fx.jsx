import { useRef, useEffect } from 'react'
export function Reveal({ children, className = '', delay = 0, ...p }) {
  const r = useRef()
  useEffect(() => { const o = new IntersectionObserver(([e]) => { if (e.isIntersecting) { r.current.classList.add('in'); o.disconnect() } }, { threshold: .15 }); o.observe(r.current); return () => o.disconnect() }, [])
  return <div ref={r} className={'rv ' + className} style={{ transitionDelay: delay + 's' }} {...p}>{children}</div>
}
export function Counter({ to, suffix = '' }) {
  const r = useRef()
  useEffect(() => {
    const o = new IntersectionObserver(([e]) => {
      if (!e.isIntersecting) return; o.disconnect(); const t0 = performance.now()
      const f = t => { const p = Math.min(1, (t - t0) / 1600); r.current.textContent = Math.round(to * (1 - Math.pow(1 - p, 3))).toLocaleString('en-IN'); if (p < 1) requestAnimationFrame(f) }
      requestAnimationFrame(f)
    }, { threshold: .3 }); o.observe(r.current); return () => o.disconnect()
  }, [to])
  return <h3><span ref={r}>0</span>{suffix}</h3>
}
