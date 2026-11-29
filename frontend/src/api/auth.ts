import { api } from './client'
import type { User } from './types'

export interface RegisterData {
  ime: string
  prezime: string
  email: string
  lozinka: string
}

export function loginUser(email: string, lozinka: string): Promise<User> {
  return api.post('/auth/prijava', { email: email, lozinka: lozinka })
}

export function registerUser(data: RegisterData): Promise<User> {
  return api.post('/auth/registracija', data)
}

export function logoutUser() {
  return api.post('/auth/odjava')
}

export function getCurrentUser(): Promise<User> {
  return api.get('/auth/ja')
}
