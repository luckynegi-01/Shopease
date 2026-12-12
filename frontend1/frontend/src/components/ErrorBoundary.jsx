import { Component } from 'react'
import { Link } from 'react-router-dom'

export default class ErrorBoundary extends Component {
  state = { failed: false }
  static getDerivedStateFromError() { return { failed: true } }
  componentDidCatch(e) { console.error(e) }
  render() {
    if (!this.state.failed) return this.props.children
    return <div className="empty"><h2>Something went wrong</h2><button className="btn" onClick={() => location.assign('/')}>Go home</button></div>
  }
}

export const NotFound = () => <div className="empty"><h2>404 – Page not found</h2><Link className="btn" to="/">Go home</Link></div>