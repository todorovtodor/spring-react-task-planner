import React, { useState } from 'react'
import { useNavigate, Link, useSearchParams } from 'react-router-dom'
import AuthLayout from '../components/AuthLayout'

const GOOGLE_ERRORS = {
  oauth2_failed: 'Google sign-in failed. Please try again.',
  account_exists: 'An account with this e-mail already exists. Log in with your password, then connect Google from your profile.'
}

export default function Login({ onLoginSuccess }) {
  const navigate = useNavigate()
  const [searchParams] = useSearchParams()
  const [email, setEmail] = useState('')
  const [password, setPassword] = useState('')
  const [error, setError] = useState(
    GOOGLE_ERRORS[searchParams.get('error')] || ''
  )
  const [loading, setLoading] = useState(false)

  async function handleSubmit(e) {
    e.preventDefault()
    setError('')
    setLoading(true)

    try {
      const res = await fetch('/api/auth/login', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ email, password })
      })

      if (!res.ok) {
        const data = await res.json().catch(() => ({}))
        throw new Error(data.message || 'Login failed')
      }

      // the server set the session cookie; App re-reads the user from /api/auth/me
      await onLoginSuccess()
      navigate('/')
    } catch (err) {
      setError(err.message)
    } finally {
      setLoading(false)
    }
  }

  function handleGoogleLogin() {
    window.location.href = '/oauth2/authorization/google'
  }

  return (
    <AuthLayout title="Log in">
      <form onSubmit={handleSubmit} className="stack">
        <label>
          Email
          <input type="email" autoComplete="email" value={email} onChange={e => setEmail(e.target.value)} required />
        </label>
        <label>
          Password
          <input type="password" autoComplete="current-password" value={password} onChange={e => setPassword(e.target.value)} required />
        </label>
        {error && <p className="error" role="alert">{error}</p>}
        <button type="submit" disabled={loading} className="btn primary">
          {loading ? 'Logging in...' : 'Log in'}
        </button>
        <button type="button" onClick={handleGoogleLogin} className="btn">Sign in with Google</button>
      </form>
      <p>Don't have an account? <Link to="/register">Register</Link></p>
    </AuthLayout>
  )
}
