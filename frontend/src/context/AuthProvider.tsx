import { useEffect, useState } from 'react'
import { deleteMyAccount, getCurrentUser, loginUser, loginWithCode, logoutUser, registerUser, type RegisterData } from '../api/auth'
import type { User } from '../api/types'
import { AuthContext } from './AuthContext'

function AuthProvider({ children }: { children: React.ReactNode }) {
  const [user, setUser] = useState<User | null>(null)
  const [loading, setLoading] = useState(true)

  useEffect(() => {
    getCurrentUser()
      .then((data) => {
        setUser(data)
        setLoading(false)
      })
      .catch(() => {
        setUser(null)
        setLoading(false)
      })
  }, [])

  useEffect(() => {
    function sessionExpired() {
      setUser(null)
    }
    window.addEventListener('sesija-istekla', sessionExpired)
    return () => window.removeEventListener('sesija-istekla', sessionExpired)
  }, [])

  async function login(email: string, password: string) {
    const data = await loginUser(email, password)
    if ('twoFactorRequired' in data) {
      return true
    }
    setUser(data)
    return false
  }

  async function loginSecondStep(code: string) {
    const data = await loginWithCode(code)
    setUser(data)
  }

  async function register(registerData: RegisterData) {
    const data = await registerUser(registerData)
    setUser(data)
  }

  async function logout() {
    await logoutUser().catch(() => null)
    setUser(null)
  }

  async function deleteAccount(password: string) {
    await deleteMyAccount(password)
    setUser(null)
  }

  return (
    <AuthContext.Provider value={{ user, loading, login, loginSecondStep, register, logout, deleteAccount }}>
      {children}
    </AuthContext.Provider>
  )
}

export default AuthProvider
