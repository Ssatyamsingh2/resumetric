import { useEffect, useState } from 'react'
import { Link, useSearchParams } from 'react-router-dom'
import client from '../api/client.js'

export default function VerifyEmail() {
  const [params] = useSearchParams()
  const [status, setStatus] = useState('checking') // checking | success | error
  const [message, setMessage] = useState('')

  useEffect(() => {
    const token = params.get('token')
    if (!token) {
      setStatus('error')
      setMessage('Missing verification token.')
      return
    }
    client.get('/api/auth/verify-email', { params: { token } })
      .then((res) => {
        setStatus('success')
        setMessage(res.data.message)
      })
      .catch((err) => {
        setStatus('error')
        setMessage(err.response?.data?.message || 'Verification failed.')
      })
  }, [params])

  return (
    <div className="auth-shell">
      <div className="auth-card">
        <h1>{status === 'success' ? 'Email verified' : status === 'error' ? 'Verification failed' : 'Verifying…'}</h1>
        <p className="muted">{message}</p>
        {status !== 'checking' && (
          <Link className="btn-primary" to="/login">Go to login</Link>
        )}
      </div>
    </div>
  )
}
