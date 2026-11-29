import { createContext } from 'react'
import type { User } from '../api/types'
import type { RegisterData } from '../api/auth'

export interface AuthContextValue {
  user: User | null
  loading: boolean
  login: (email: string, lozinka: string) => Promise<void>
  register: (data: RegisterData) => Promise<void>
  logout: () => Promise<void>
}

export const AuthContext = createContext<AuthContextValue | null>(null)
