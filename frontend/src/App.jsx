import React, { useState, useEffect } from 'react'
import { BrowserRouter, Routes, Route, Navigate, useSearchParams } from 'react-router-dom'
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
  const [searchParams] = useSearchParams()

  useEffect(() => {
    checkAuth()
    document.documentElement.setAttribute('data-theme', theme)
  }, [theme])

  async function checkAuth() {
    try {
      // Check for OAuth2 callback parameter
      const userParam = searchParams.get('u')
      if (userParam) {
        const userJson = atob(userParam)
        const user = JSON.parse(userJson)
        localStorage.setItem('user', JSON.stringify(user))
        setUser(user)
        // Clean up URL
        window.history.replaceState({}, document.title, '/')
      } else {
        // Check if user is in localStorage (logged in)
        const storedUser = localStorage.getItem('user')
        if (storedUser) {
          setUser(JSON.parse(storedUser))
        } else {
          setUser(null)
        }
      }
    } catch (err) {
      console.error('Auth check failed:', err)
      setUser(null)
    } finally {
      setLoading(false)
    }
  }

  function handleLogout() {
    setUser(null)
    localStorage.removeItem('user')
    window.location.href = '/login'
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
