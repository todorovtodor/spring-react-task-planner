import React, { useState } from 'react'
import { Link, useNavigate, useLocation } from 'react-router-dom'

export default function Navigation({ user, onLogout, theme, onThemeToggle }) {
  const navigate = useNavigate()
  const location = useLocation()
  const [showUserMenu, setShowUserMenu] = useState(false)

  function handleLogout() {
    fetch('/logout', { method: 'POST' })
    onLogout()
    navigate('/login')
  }

  function isActive(path) {
    return location.pathname === path ? 'active' : ''
  }

  if (!user) return null

  return (
    <nav className="navbar">
      <div className="nav-container">
        <Link to="/" className="nav-brand">
          📝 TodoApp
        </Link>
        
        <div className="nav-links">
          <Link to="/" className={`nav-link ${isActive('/')}`}>
            Tasks
          </Link>
          <Link to="/settings" className={`nav-link ${isActive('/settings')}`}>
            Settings
          </Link>
        </div>

        <div className="nav-user">
          <button className="theme-toggle" onClick={() => onThemeToggle(theme === 'light' ? 'dark' : 'light')}>
            {theme === 'light' ? '🌙' : '☀️'}
          </button>
          
          <div className="user-menu">
            <button className="user-btn" onClick={() => setShowUserMenu(!showUserMenu)}>
              👤 {user.username}
            </button>
            {showUserMenu && (
              <div className="user-dropdown">
                <button className="dropdown-item" onClick={() => { navigate('/profile'); setShowUserMenu(false) }}>Profile</button>
                <hr />
                <button className="dropdown-item logout-btn" onClick={handleLogout}>
                  Logout
                </button>
              </div>
            )}
          </div>
        </div>
      </div>
    </nav>
  )
}
