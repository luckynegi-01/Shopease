import { Routes, Route, Navigate, useLocation } from 'react-router-dom'
import { useEffect } from 'react'
import { useApp } from './AppContext'
import Navbar from './components/Navbar'
import Shell from './components/Shell'
import Home from './pages/Home'
import Landing from './pages/Landing'
import Auth from './pages/Auth'
import { ForgotPassword, VerifyCode, ResetPassword } from './components/ForgotPassword'
import Store from './pages/Store'
import Dashboard from './pages/Dashboard'
import CustomerHome from './pages/CustomerHome'
import Seller from './pages/Seller'
import AdminPanel from './pages/AdminPanel'
import Product from './pages/Product'
import Policy from './pages/Policy'
import Account from './pages/Account'
import ProductSearch from './pages/ProductSearch'
import { NotFound } from './components/ErrorBoundary'
const Guard = ({ role, children }) => { const { user, role: r, home } = useApp(); return !user ? <Navigate to="/login" replace /> : r !== role ? <Navigate to={home} replace /> : children }
const Public = ({ children }) => { const { user, home } = useApp(); return user ? <Navigate to={home} replace /> : children }
export default function App() {
  const { user } = useApp(), { pathname, hash } = useLocation()
  useEffect(() => { if (!hash) window.scrollTo(0, 0) }, [pathname, hash])
  const routes = <Routes>
    <Route path="/" element={<Public><Landing /></Public>} />
    <Route path="/about" element={<Public><Home /></Public>} />
    <Route path="/login" element={<Public><Auth mode="login" /></Public>} />
    <Route path="/register" element={<Public><Auth mode="register" /></Public>} />
    <Route path="/forgot-password" element={<Public><ForgotPassword /></Public>} />
    <Route path="/verify-code" element={<Public><VerifyCode /></Public>} />
    <Route path="/reset-password" element={<Public><ResetPassword /></Public>} />
    <Route path="/search" element={<ProductSearch />} />
    <Route path="/product/:id" element={<Product />} />
    <Route path="/store" element={<Store />} />
    <Route path="/store/:slug" element={<Store />} />
    <Route path="/home" element={<Guard role="customer"><CustomerHome /></Guard>} />
    <Route path="/dashboard/*" element={<Guard role="customer"><Dashboard /></Guard>} />
    <Route path="/seller/*" element={<Guard role="seller"><Seller /></Guard>} />
    <Route path="/admin/*" element={<Guard role="admin"><AdminPanel /></Guard>} />
        {['/terms', '/privacy', '/refund-policy', '/shipping-policy', '/contact'].map(p => <Route key={p} path={p} element={<Policy />} />)}
    <Route path="/account" element={<Account />} />
    <Route path="*" element={<NotFound />} />  </Routes>
  return user ? <Shell>{routes}</Shell> : pathname === '/' ? <main>{routes}</main> : <><Navbar /><main>{routes}</main></>
}