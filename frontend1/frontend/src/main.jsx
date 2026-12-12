import React from 'react'
import { createRoot } from 'react-dom/client'
import { BrowserRouter } from 'react-router-dom'
import { AppProvider } from './AppContext'
import App from './App'
import ErrorBoundary from './components/ErrorBoundary'
import './styles.css'
createRoot(document.getElementById('root')).render(<ErrorBoundary><BrowserRouter><AppProvider><App /></AppProvider></BrowserRouter></ErrorBoundary>)