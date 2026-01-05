import React, { useState, useEffect } from 'react'
import { useNavigate, Link, useSearchParams } from 'react-router-dom'

export default function Login({ onLoginSuccess }) {
  const navigate = useNavigate()
  const [searchParams] = useSearchParams()
  const [email, setEmail] = useState('')
  const [password, setPassword] = useState('')
  const [error, setError] = useState('')
  const [loading, setLoading] = useState(false)

  useEffect(() => {
    // Handle OAuth2 redirect callback
    const userParam = searchParams.get('u')
    if (userParam) {
      try {
        const userJson = atob(userParam)
        const user = JSON.parse(userJson)
        localStorage.setItem('user', JSON.stringify(user))
        onLoginSuccess()
        navigate('/')
      } catch (err) {
        setError('OAuth2 login failed: ' + err.message)
      }
    }
  }, [searchParams, onLoginSuccess, navigate])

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
        const data = await res.json()
        throw new Error(data.message || 'Login failed')
      }

      const user = await res.json()
      // Store user in localStorage
      localStorage.setItem('user', JSON.stringify(user))
      
      onLoginSuccess()
      navigate('/')
    } catch (err) {
      setError(err.message)
    } finally {
      setLoading(false)
    }
  }

  function handleGoogleLogin() {
    console.log('Google login button clicked')
    console.log('Redirecting to /oauth2/authorization/google')
    window.location.href = '/oauth2/authorization/google'
  }

  return (
    <div className="auth-page">
      <div className="auth-card">
        <h1>Login</h1>
        {error && <div className="error">{error}</div>}
        
        <form onSubmit={handleSubmit} className="auth-form">
          <div className="form-group">
            <label>Email</label>
            <input
              type="email"
              value={email}
              onChange={(e) => setEmail(e.target.value)}
              required
            />
          </div>
          <div className="form-group">
            <label>Password</label>
            <input
              type="password"
              value={password}
              onChange={(e) => setPassword(e.target.value)}
              required
            />
          </div>
          <button type="submit" disabled={loading} className="btn btn-primary">
            {loading ? 'Logging in...' : 'Login'}
          </button>
        </form>

        <div className="divider">OR</div>

        <button type="button" onClick={handleGoogleLogin} className="btn btn-google">
          Sign in with Google
        </button>

        <p className="auth-link">
          Don't have an account? <Link to="/register">Register</Link>
        </p>
      </div>
    </div>
  )
}
