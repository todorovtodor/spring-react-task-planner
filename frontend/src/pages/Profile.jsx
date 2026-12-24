import React, { useState, useEffect } from 'react'
import { useNavigate } from 'react-router-dom'

const PROVIDERS = { LOCAL: 'Email and password', GOOGLE: 'Google' }
const PASSWORD_FIELDS = [
  ['oldPassword', 'Current password', 'current-password'],
  ['newPassword', 'New password', 'new-password'],
  ['confirmPassword', 'Confirm new password', 'new-password']
]

export default function Profile({ onUserUpdate }) {
  const navigate = useNavigate()
  const [user, setUser] = useState(null)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  const [passwordError, setPasswordError] = useState('')
  const [saving, setSaving] = useState(false)
  const [success, setSuccess] = useState('')
  const [editing, setEditing] = useState(false)
  const [form, setForm] = useState({})
  const [passwordForm, setPasswordForm] = useState({ oldPassword: '', newPassword: '', confirmPassword: '' })
  const [changingPassword, setChangingPassword] = useState(false)

  useEffect(() => {
    fetchUserProfile()
  }, [])

  async function fetchUserProfile() {
    try {
      const res = await fetch('/api/auth/me')
      if (!res.ok) {
        navigate('/login')
        return
      }
      const userData = await res.json()
      setUser(userData)
      setForm(userData)
      setLoading(false)
    } catch (err) {
      console.error('Profile initialization error:', err)
      setError(err.message)
      setLoading(false)
    }
  }

  async function handleUpdateProfile(e) {
    e.preventDefault()
    setSaving(true)
    try {
      const res = await fetch('/api/auth/profile', {
        method: 'PUT',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify(form)
      })
      if (!res.ok) {
        const errData = await res.json().catch(() => ({}))
        throw new Error(errData.message || 'Failed to update profile')
      }
      const updated = await res.json()
      setUser(updated)
      setForm(updated)
      setError('')
      setEditing(false)
      onUserUpdate && onUserUpdate()
      setSuccess('Profile updated successfully!')
      setTimeout(() => setSuccess(''), 3000)
    } catch (err) {
      setError(err.message)
    } finally {
      setSaving(false)
    }
  }

  function closePasswordForm() {
    setChangingPassword(false)
    setPasswordForm({ oldPassword: '', newPassword: '', confirmPassword: '' })
    setPasswordError('')
  }

  async function handleChangePassword(e) {
    e.preventDefault()
    setPasswordError('')
    if (passwordForm.newPassword !== passwordForm.confirmPassword) {
      setPasswordError('New passwords do not match')
      return
    }
    if (passwordForm.newPassword.length < 6) {
      setPasswordError('Password must be at least 6 characters')
      return
    }

    setSaving(true)
    try {
      const res = await fetch('/api/auth/change-password', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({
          oldPassword: passwordForm.oldPassword,
          newPassword: passwordForm.newPassword
        })
      })
      if (!res.ok) {
        const errData = await res.json().catch(() => ({}))
        throw new Error(errData.message || 'Failed to change password')
      }
      setPasswordForm({ oldPassword: '', newPassword: '', confirmPassword: '' })
      setChangingPassword(false)
      setSuccess('Password changed successfully!')
      setTimeout(() => setSuccess(''), 3000)
    } catch (err) {
      setPasswordError(err.message)
    } finally {
      setSaving(false)
    }
  }

  if (loading) return <p className="note" role="status">Loading profile...</p>
  if (error && !user) {
    return (
      <div className="stack narrow">
        <p className="error" role="alert">{error}</p>
        <button type="button" className="btn primary" onClick={() => navigate('/login')}>Back to login</button>
      </div>
    )
  }

  return (
    <div className="narrow">
      <h1>Profile</h1>
      {success && <p className="success" role="status">{success}</p>}

      {!editing ? (
        <>
          <dl>
            <dt>Username</dt>
            <dd>{user.username}</dd>
            <dt>Email</dt>
            <dd>{user.email}</dd>
            {user.authProvider && (
              <>
                <dt>Sign-in method</dt>
                <dd>{PROVIDERS[user.authProvider] || user.authProvider}</dd>
              </>
            )}
          </dl>
          <div className="actions">
            <button type="button" className="btn primary" onClick={() => setEditing(true)}>Edit profile</button>
            {!user.googleConnected && (
              <button type="button" className="btn" onClick={() => { window.location.href = '/oauth2/authorization/google' }}>
                Connect Google Calendar
              </button>
            )}
            {user.authProvider === 'LOCAL' && !changingPassword && (
              <button type="button" className="btn" onClick={() => setChangingPassword(true)}>Change password</button>
            )}
          </div>
        </>
      ) : (
        <form className="stack" onSubmit={handleUpdateProfile}>
          <label>
            Username
            <input value={form.username} onChange={e => setForm({ ...form, username: e.target.value })} required />
          </label>
          <label>
            Email
            <input type="email" value={form.email} onChange={e => setForm({ ...form, email: e.target.value })} required />
          </label>
          {error && <p className="error" role="alert">{error}</p>}
          <div className="actions">
            <button type="submit" className="btn primary" disabled={saving}>{saving ? 'Saving...' : 'Save'}</button>
            <button type="button" className="btn" onClick={() => { setEditing(false); setForm(user); setError('') }}>Cancel</button>
          </div>
        </form>
      )}

      {changingPassword && !editing && (
        <form className="stack" onSubmit={handleChangePassword}>
          <h2>Change password</h2>
          {PASSWORD_FIELDS.map(([name, label, autoComplete]) => (
            <label key={name}>
              {label}
              <input
                type="password"
                autoComplete={autoComplete}
                value={passwordForm[name]}
                onChange={e => setPasswordForm({ ...passwordForm, [name]: e.target.value })}
                required
              />
            </label>
          ))}
          {passwordError && <p className="error" role="alert">{passwordError}</p>}
          <div className="actions">
            <button type="submit" className="btn primary" disabled={saving}>{saving ? 'Changing...' : 'Change password'}</button>
            <button type="button" className="btn" onClick={closePasswordForm}>Cancel</button>
          </div>
        </form>
      )}
    </div>
  )
}
