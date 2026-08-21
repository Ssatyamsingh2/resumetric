import { Link, useNavigate } from 'react-router-dom'
import { useAuth } from '../context/AuthContext.jsx'

export default function Navbar() {
  const { user, logout } = useAuth()
  const navigate = useNavigate()

  return (
    <header className="nav">
      <Link to="/" className="nav-brand">
        <span className="nav-mark">RM</span>
        <span>ResuMetric</span>
      </Link>
      {user && (
        <div className="nav-user">
          <span>{user.fullName}</span>
          <button
            className="btn-ghost"
            onClick={() => { logout(); navigate('/login') }}
          >
            Log out
          </button>
        </div>
      )}
    </header>
  )
}
