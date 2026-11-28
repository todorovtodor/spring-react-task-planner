import React, { useState, useEffect } from 'react'
import { BrowserRouter, Routes, Route, Navigate } from 'react-router-dom'
import Login from './pages/Login'
import Register from './pages/Register'
import TaskList from './pages/TaskList'
import Profile from './pages/Profile'
import Settings from './pages/Settings'
import Navigation from './components/Navigation'
import './App.css'

function AppContent() {
  const [user, setUser] = useState(null)
  const [loading, setLoading] = useState(true)
  const [theme, setTheme] = useState(localStorage.getItem('theme') || 'light')

  useEffect(() => {
    checkAuth()
  }, [])

  useEffect(() => {
    document.documentElement.setAttribute('data-theme', theme)
  }, [theme])

  // The server session (JSESSIONID cookie) is the only source of truth for "who is logged in".
  async function checkAuth() {
    try {
      const res = await fetch('/api/auth/me')
      setUser(res.ok ? await res.json() : null)
    } catch (err) {
      console.error('Auth check failed:', err)
      setUser(null)
    } finally {
      setLoading(false)
    }
  }

  async function handleLogout() {
    try {
      await fetch('/api/auth/logout', { method: 'POST' })
    } finally {
      setUser(null)
      window.location.href = '/login'
    }
  }

  function toggleTheme() {
    const newTheme = theme === 'light' ? 'dark' : 'light'
    setTheme(newTheme)
    localStorage.setItem('theme', newTheme)
  }

  if (loading) {
    return <div className="loading">Loading...</div>
  }

  return (
    <div className={`app theme-${theme}`}>
      {user && <Navigation user={user} onLogout={handleLogout} onThemeToggle={toggleTheme} theme={theme} />}
      <main className="main-content">
        <Routes>
          <Route path="/login" element={user ? <Navigate to="/" /> : <Login onLoginSuccess={checkAuth} />} />
          <Route path="/register" element={user ? <Navigate to="/" /> : <Register />} />
          <Route path="/" element={user ? <TaskList user={user} /> : <Navigate to="/login" />} />
          <Route path="/profile" element={user ? <Profile user={user} onUserUpdate={checkAuth} /> : <Navigate to="/login" />} />
          <Route path="/settings" element={user ? <Settings onThemeChange={toggleTheme} theme={theme} /> : <Navigate to="/login" />} />
        </Routes>
      </main>
    </div>
  )
}

export default function App() {
  return (
    <BrowserRouter>
      <AppContent />
    </BrowserRouter>
  )
}
