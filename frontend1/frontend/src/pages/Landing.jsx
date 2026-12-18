import { Link } from 'react-router-dom'
import StoneHouseScrollHero from '../components/StoneHouseScrollHero'

const css = `
.landing-auth{position:fixed;top:auto;height:auto;left:50%;bottom:max(16px,env(safe-area-inset-bottom));transform:translateX(-50%);z-index:50;
  display:flex;align-items:center;gap:6px;padding:6px;border-radius:999px;
  background:rgba(17,16,13,.62);backdrop-filter:blur(14px);-webkit-backdrop-filter:blur(14px);
  border:1px solid rgba(245,239,230,.18);box-shadow:0 8px 30px rgba(0,0,0,.35)}
.landing-auth a{padding:10px 20px;border-radius:999px;font-weight:600;font-size:14px;color:#f5efe6;white-space:nowrap;transition:background .2s,color .2s}
.landing-auth a:hover{background:rgba(245,239,230,.14)}
.landing-auth a.primary{background:#f5efe6;color:#16140f}
.landing-auth a.primary:hover{background:#fff}
@media (max-width:420px){.landing-auth a{padding:9px 14px;font-size:13px}}
`

// Website kholte hi (login se pehle) yahi page dikhega.
export default function Landing() {
  return <>
    <style>{css}</style>
    <StoneHouseScrollHero />
    <div className="landing-auth" role="navigation" aria-label="Account">
      <Link to="/store">Shop</Link>
      <Link to="/login">Login</Link>
      <Link className="primary" to="/register">Sign up</Link>
    </div>
  </>
}