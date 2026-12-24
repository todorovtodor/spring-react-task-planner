import React from 'react'

export default function Settings({ theme, onThemeChange }) {
  return (
    <div className="narrow">
      <h1>Settings</h1>

      <h2>Theme</h2>
      <div className="filters" role="group" aria-label="Theme">
        {['light', 'dark'].map(option => (
          <button key={option} type="button" aria-pressed={theme === option} onClick={() => onThemeChange(option)}>
            {option === 'light' ? 'Light' : 'Dark'}
          </button>
        ))}
      </div>

      <h2>About</h2>
      <p>Task Planner 1.0. Tasks with a start and end time, synced to Google Calendar.</p>
    </div>
  )
}
