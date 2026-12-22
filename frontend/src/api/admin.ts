import { api } from './client'
import type {
  AdminProduct,
  AdminProductListItem,
  AdminUser,
  CustomerRow,
  ProductRequest,
  ProductSalesRow,
  SalesRow,
} from './types'

export interface AdminProductList {
  items: AdminProductListItem[]
  page: number
  size: number
  totalItems: number
  totalPages: number
}

export async function getAdminProducts(q: string, active: string, page: number): Promise<AdminProductList> {
  const params = new URLSearchParams()
  if (q) params.set('q', q)
  if (active) params.set('active', active)
  params.set('page', String(page))
  params.set('size', '20')
  return api.get('/admin/products?' + params.toString())
}

export async function getAdminProduct(id: number): Promise<AdminProduct> {
  return api.get('/admin/products/' + id)
}

export async function createProduct(data: ProductRequest): Promise<AdminProduct> {
  return api.post('/admin/products', data)
}

export async function updateProduct(id: number, data: ProductRequest): Promise<AdminProduct> {
  return api.put('/admin/products/' + id, data)
}

export async function uploadProductImage(id: number, file: File): Promise<AdminProduct> {
  const formData = new FormData()
  formData.append('file', file)
  return api.post('/admin/products/' + id + '/image', formData)
}

export async function deleteProductImage(id: number): Promise<AdminProduct> {
  return api.delete('/admin/products/' + id + '/image')
}

export async function setProductActive(id: number, active: boolean): Promise<AdminProduct> {
  return api.patch('/admin/products/' + id + '/active', { active: active })
}

export async function setStock(productId: number, quantity: number) {
  return api.put('/admin/stock/' + productId, { quantity: quantity })
}

export async function createCategory(name: string, parentId: number | null) {
  return api.post('/admin/categories', { name: name, parentId: parentId })
}

export async function updateCategory(id: number, name: string, parentId: number | null) {
  return api.put('/admin/categories/' + id, { name: name, parentId: parentId })
}

export async function createAttribute(name: string, value: string) {
  return api.post('/admin/attributes', { name: name, value: value })
}

export async function updateAttribute(id: number, name: string, value: string) {
  return api.put('/admin/attributes/' + id, { name: name, value: value })
}

export interface TwoFactorStatus {
  enabled: boolean
  required: boolean
  backupCodesLeft: number
}

export interface TwoFactorSetup {
  secret: string
  otpauthUri: string
}

export async function getTwoFactorStatus(): Promise<TwoFactorStatus> {
  return api.get('/admin/2fa')
}

export async function startTwoFactorSetup(password: string): Promise<TwoFactorSetup> {
  return api.post('/admin/2fa/setup', { password: password })
}

export async function enableTwoFactor(code: string): Promise<{ backupCodes: string[] }> {
  return api.post('/admin/2fa/enable', { code: code })
}

export async function newBackupCodes(password: string, code: string): Promise<{ backupCodes: string[] }> {
  return api.post('/admin/2fa/backup-codes', { password: password, code: code })
}

export async function disableTwoFactor(password: string, code: string) {
  return api.post('/admin/2fa/disable', { password: password, code: code })
}

export interface AuditLogItem {
  id: number
  createdAt: string
  action: string
  userId: number | null
  userEmail: string | null
  entity: string | null
  oldValue: string | null
  newValue: string | null
  ipAddress: string | null
}

export interface AuditLogList {
  items: AuditLogItem[]
  page: number
  size: number
  totalItems: number
  totalPages: number
}

export async function getAuditLog(action: string, userId: string, page: number): Promise<AuditLogList> {
  const params = new URLSearchParams()
  if (action) params.set('action', action)
  if (userId) params.set('userId', userId)
  params.set('page', String(page))
  params.set('size', '20')
  return api.get('/admin/audit-log?' + params.toString())
}

export interface AdminUserList {
  items: AdminUser[]
  page: number
  size: number
  totalItems: number
  totalPages: number
}

export async function getUsers(q: string, role: string, active: string, page: number): Promise<AdminUserList> {
  const params = new URLSearchParams()
  if (q) params.set('q', q)
  if (role) params.set('role', role)
  if (active) params.set('active', active)
  params.set('page', String(page))
  params.set('size', '20')
  return api.get('/admin/users?' + params.toString())
}

export async function changeUserRole(id: number, role: string): Promise<AdminUser> {
  return api.put('/admin/users/' + id + '/role', { role: role })
}

export async function setUserActive(id: number, active: boolean): Promise<AdminUser> {
  return api.put('/admin/users/' + id + '/active', { active: active })
}

function reportParams(from: string, to: string) {
  const params = new URLSearchParams()
  if (from) params.set('from', from)
  if (to) params.set('to', to)
  return params.toString()
}

export async function getSalesReport(from: string, to: string): Promise<SalesRow[]> {
  return api.get('/admin/reports/sales?' + reportParams(from, to))
}

export async function getProductsReport(from: string, to: string): Promise<ProductSalesRow[]> {
  return api.get('/admin/reports/products?' + reportParams(from, to) + '&limit=10')
}

export async function getCustomersReport(from: string, to: string): Promise<CustomerRow[]> {
  return api.get('/admin/reports/customers?' + reportParams(from, to) + '&limit=10')
}
