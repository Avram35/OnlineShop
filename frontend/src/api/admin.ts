import { api } from './client'
import type { AdminProduct, AdminProductListItem, ProductRequest } from './types'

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
