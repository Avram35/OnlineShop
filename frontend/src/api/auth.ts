import { api } from './client'
import type { User } from './types'

export interface RegisterData {
  firstName: string
  lastName: string
  email: string
  password: string
}

export function loginUser(email: string, password: string): Promise<User> {
  return api.post('/auth/login', { email: email, password: password })
}

export function registerUser(data: RegisterData): Promise<User> {
  return api.post('/auth/register', data)
}

export function logoutUser() {
  return api.post('/auth/logout')
}

export function getCurrentUser(): Promise<User> {
  return api.get('/auth/me')
}
