import React, { useState, useEffect } from 'react'

export default function Settings({ theme, onThemeChange }) {
  const [settings, setSettings] = useState({ theme: theme || 'light' })

  useEffect(() => {
    setSettings({ theme: theme || 'light' })
  }, [theme])

  function handleThemeChange(newTheme) {
    setSettings({ theme: newTheme })
    onThemeChange(newTheme)
  }

  return (
    <div className="settings-page">
      <h1>Settings</h1>

      <div className="settings-card">
        <h2>Appearance</h2>
        <div className="settings-group">
          <label>Theme</label>
          <div className="theme-options">
            <button
              className={`theme-btn ${settings.theme === 'light' ? 'active' : ''}`}
              onClick={() => handleThemeChange('light')}
            >
              ☀️ Light
            </button>
            <button
              className={`theme-btn ${settings.theme === 'dark' ? 'active' : ''}`}
              onClick={() => handleThemeChange('dark')}
            >
              🌙 Dark
            </button>
          </div>
        </div>
      </div>

      <div className="settings-card">
        <h2>About</h2>
        <p>TodoApp v1.0</p>
        <p>A simple task management application with Google Calendar integration.</p>
      </div>
    </div>
  )
}
