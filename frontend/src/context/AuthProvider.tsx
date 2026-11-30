import { useEffect, useState } from 'react'
import { getCurrentUser, loginUser, logoutUser, registerUser, type RegisterData } from '../api/auth'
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

  async function login(email: string, password: string) {
    const data = await loginUser(email, password)
    setUser(data)
  }

  async function register(registerData: RegisterData) {
    const data = await registerUser(registerData)
    setUser(data)
  }

  async function logout() {
    try {
      await logoutUser()
    } catch {
      console.log('Greska pri odjavi')
    }
    setUser(null)
  }

  return (
    <AuthContext.Provider value={{ user, loading, login, register, logout }}>
      {children}
    </AuthContext.Provider>
  )
}

export default AuthProvider
