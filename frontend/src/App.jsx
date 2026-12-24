import React, { useState, useEffect } from 'react'
import { BrowserRouter, Routes, Route, Navigate } from 'react-router-dom'
import Login from './pages/Login'
import Register from './pages/Register'
import TaskList from './pages/TaskList'
import Profile from './pages/Profile'
import Settings from './pages/Settings'
import Navigation from './components/Navigation'
import './App.css'

const systemDark = window.matchMedia('(prefers-color-scheme: dark)')

function AppContent() {
  const [user, setUser] = useState(null)
  const [loading, setLoading] = useState(true)
  const [theme, setTheme] = useState(() => localStorage.getItem('theme') || (systemDark.matches ? 'dark' : 'light'))

  useEffect(() => {
    checkAuth()
  }, [])

  useEffect(() => {
    document.documentElement.setAttribute('data-theme', theme)
  }, [theme])

  // Until the user picks a theme, follow the system.
  useEffect(() => {
    const follow = e => { if (!localStorage.getItem('theme')) setTheme(e.matches ? 'dark' : 'light') }
    systemDark.addEventListener('change', follow)
    return () => systemDark.removeEventListener('change', follow)
  }, [])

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

  function chooseTheme(newTheme) {
    setTheme(newTheme)
    localStorage.setItem('theme', newTheme)
  }

  if (loading) {
    return <p className="loading" role="status">Loading...</p>
  }

  return (
    <>
      {user && <Navigation user={user} onLogout={handleLogout} theme={theme} onThemeChange={chooseTheme} />}
      <main className="page">
        <Routes>
          <Route path="/login" element={user ? <Navigate to="/" /> : <Login onLoginSuccess={checkAuth} />} />
          <Route path="/register" element={user ? <Navigate to="/" /> : <Register />} />
          <Route path="/" element={user ? <TaskList /> : <Navigate to="/login" />} />
          <Route path="/profile" element={user ? <Profile onUserUpdate={checkAuth} /> : <Navigate to="/login" />} />
          <Route path="/settings" element={user ? <Settings theme={theme} onThemeChange={chooseTheme} /> : <Navigate to="/login" />} />
        </Routes>
      </main>
    </>
  )
}

export default function App() {
  return (
    <BrowserRouter>
      <AppContent />
    </BrowserRouter>
  )
}
