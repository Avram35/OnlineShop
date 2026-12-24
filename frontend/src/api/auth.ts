import { api } from './client'
import type { User } from './types'

export interface RegisterData {
  firstName: string
  lastName: string
  email: string
  password: string
}

export interface TwoFactorRequired {
  twoFactorRequired: boolean
}

export function loginUser(email: string, password: string): Promise<User | TwoFactorRequired> {
  return api.post('/auth/login', { email: email, password: password })
}

export function loginWithCode(code: string): Promise<User> {
  return api.post('/auth/login/2fa', { code: code })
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

export function requestPasswordReset(email: string) {
  return api.post('/auth/password-reset/request', { email: email })
}

export function confirmPasswordReset(token: string, newPassword: string) {
  return api.post('/auth/password-reset/confirm', { token: token, newPassword: newPassword })
}

export function deleteMyAccount(password: string) {
  return api.delete('/account', { password: password })
}

export function changePassword(currentPassword: string, newPassword: string) {
  return api.put('/account/password', { currentPassword: currentPassword, newPassword: newPassword })
}
