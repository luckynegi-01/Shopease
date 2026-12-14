import React from 'react'
import { createRoot } from 'react-dom/client'
import { BrowserRouter } from 'react-router-dom'
import { AppProvider } from './AppContext'
import App from './App'
import ErrorBoundary from './components/ErrorBoundary'
import './styles.css'
import { loadCategories } from './categories'
const render = () => createRoot(document.getElementById('root')).render(<ErrorBoundary><BrowserRouter><AppProvider><App /></AppProvider></BrowserRouter></ErrorBoundary>)
// Server slow ho to 1.5 second se zyada wait nahi karna
Promise.race([loadCategories(), new Promise(r => setTimeout(r, 1500))]).catch(() => {}).finally(render)

// PWA: sirf production build mein, taaki development mein purani files cache na hon
if (import.meta.env.PROD && 'serviceWorker' in navigator) {
  window.addEventListener('load', () => navigator.serviceWorker.register('/sw.js').catch(() => {}))
}
