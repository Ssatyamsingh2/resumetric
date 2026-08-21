import { createContext, useContext, useState } from 'react'

const AuthContext = createContext(null)

export function AuthProvider({ children }) {
  const [user, setUser] = useState(() => {
    const raw = localStorage.getItem('resumetric_user')
    return raw ? JSON.parse(raw) : null
  })

  const login = (token, userInfo) => {
    localStorage.setItem('resumetric_token', token)
    localStorage.setItem('resumetric_user', JSON.stringify(userInfo))
    setUser(userInfo)
  }

  const logout = () => {
    localStorage.removeItem('resumetric_token')
    localStorage.removeItem('resumetric_user')
    setUser(null)
  }

  return (
    <AuthContext.Provider value={{ user, login, logout }}>
      {children}
    </AuthContext.Provider>
  )
}

export const useAuth = () => useContext(AuthContext)
