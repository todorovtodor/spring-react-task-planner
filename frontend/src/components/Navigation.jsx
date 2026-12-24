import React, { useState, useEffect, useRef } from 'react'
import { Link, NavLink, useNavigate } from 'react-router-dom'

export default function Navigation({ user, onLogout, theme, onThemeChange }) {
  const navigate = useNavigate()
  const [open, setOpen] = useState(false)
  const menu = useRef(null)
  const next = theme === 'light' ? 'dark' : 'light'

  useEffect(() => {
    if (!open) return
    const onPointerDown = e => { if (!menu.current.contains(e.target)) setOpen(false) }
    const onKeyDown = e => {
      if (e.key !== 'Escape') return
      setOpen(false)
      menu.current.querySelector('button').focus()
    }
    document.addEventListener('pointerdown', onPointerDown)
    document.addEventListener('keydown', onKeyDown)
    return () => {
      document.removeEventListener('pointerdown', onPointerDown)
      document.removeEventListener('keydown', onKeyDown)
    }
  }, [open])

  async function handleLogout() {
    await onLogout()
    navigate('/login')
  }

  return (
    <header className="topbar">
      <Link to="/" className="brand">Task Planner</Link>
      <nav aria-label="Main">
        <NavLink to="/" end>Tasks</NavLink>
        <NavLink to="/settings">Settings</NavLink>
      </nav>
      <div className="user-menu" ref={menu}>
        <button type="button" className="btn quiet" aria-expanded={open} onClick={() => setOpen(!open)}>
          <span>{user.username}</span>
        </button>
        {open && (
          <div className="dropdown">
            <Link to="/profile" onClick={() => setOpen(false)}>Profile</Link>
            <button type="button" onClick={handleLogout}>Log out</button>
          </div>
        )}
      </div>
      <button type="button" className="btn" onClick={() => onThemeChange(next)}>
        {next === 'dark' ? 'Dark' : 'Light'} theme
      </button>
    </header>
  )
}
