import React, { useState, useEffect } from 'react'
import { useNavigate } from 'react-router-dom'

export default function Profile({ onUserUpdate }) {
  const navigate = useNavigate()
  const [user, setUser] = useState(null)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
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

  async function handleUpdateProfile() {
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
    }
  }

  async function handleChangePassword() {
    if (passwordForm.newPassword !== passwordForm.confirmPassword) {
      setError('New passwords do not match')
      return
    }
    if (passwordForm.newPassword.length < 6) {
      setError('Password must be at least 6 characters')
      return
    }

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
        const errData = await res.json()
        throw new Error(errData.message || 'Failed to change password')
      }
      setPasswordForm({ oldPassword: '', newPassword: '', confirmPassword: '' })
      setChangingPassword(false)
      setSuccess('Password changed successfully!')
      setTimeout(() => setSuccess(''), 3000)
    } catch (err) {
      setError(err.message)
    }
  }

  if (loading) return <div className="container">Loading profile...</div>
  if (error && !user) return <div className="container"><div className="error">{error}</div><button className="btn btn-primary" onClick={() => navigate('/login')}>Back to Login</button></div>

  return (
    <div className="profile-page">
      <h1>Profile</h1>
      {error && <div className="error">{error}</div>}
      {success && <div className="success">{success}</div>}

      <div className="profile-card">
        {!editing ? (
          <>
            <div className="profile-info">
              <h2>{user.username}</h2>
              <p><strong>Email:</strong> {user.email}</p>
              {user.authProvider && <p><strong>Auth Provider:</strong> {user.authProvider}</p>}
            </div>
            <div style={{ display: 'flex', gap: '10px' }}>
              <button className="btn btn-primary" onClick={() => setEditing(true)}>Edit Profile</button>
              {!user.googleConnected && (
                <button className="btn btn-secondary" onClick={() => { window.location.href = '/oauth2/authorization/google' }}>
                  Connect Google Calendar
                </button>
              )}
              {user.authProvider === 'LOCAL' && (
                <button className="btn btn-secondary" onClick={() => setChangingPassword(!changingPassword)}>
                  {changingPassword ? 'Cancel' : 'Change Password'}
                </button>
              )}
            </div>
          </>
        ) : (
          <>
            <div className="profile-form">
              <div className="form-group">
                <label>Username</label>
                <input
                  type="text"
                  value={form.username}
                  onChange={e => setForm({...form, username: e.target.value})}
                />
              </div>
              <div className="form-group">
                <label>Email</label>
                <input
                  type="email"
                  value={form.email}
                  onChange={e => setForm({...form, email: e.target.value})}
                />
              </div>
              <div className="form-actions">
                <button className="btn btn-primary" onClick={handleUpdateProfile}>Save</button>
                <button className="btn btn-secondary" onClick={() => { setEditing(false); setForm(user) }}>Cancel</button>
              </div>
            </div>
          </>
        )}
      </div>

      {changingPassword && !editing && (
        <div className="profile-card" style={{ marginTop: '20px' }}>
          <h3>Change Password</h3>
          <div className="profile-form">
            <div className="form-group">
              <label>Current Password</label>
              <input
                type="password"
                value={passwordForm.oldPassword}
                onChange={e => setPasswordForm({...passwordForm, oldPassword: e.target.value})}
                placeholder="Enter your current password"
              />
            </div>
            <div className="form-group">
              <label>New Password</label>
              <input
                type="password"
                value={passwordForm.newPassword}
                onChange={e => setPasswordForm({...passwordForm, newPassword: e.target.value})}
                placeholder="Enter new password"
              />
            </div>
            <div className="form-group">
              <label>Confirm New Password</label>
              <input
                type="password"
                value={passwordForm.confirmPassword}
                onChange={e => setPasswordForm({...passwordForm, confirmPassword: e.target.value})}
                placeholder="Confirm new password"
              />
            </div>
            <div className="form-actions">
              <button className="btn btn-primary" onClick={handleChangePassword}>Change Password</button>
              <button className="btn btn-secondary" onClick={() => { setChangingPassword(false); setPasswordForm({ oldPassword: '', newPassword: '', confirmPassword: '' }) }}>Cancel</button>
            </div>
          </div>
        </div>
      )}
    </div>
  )
}
