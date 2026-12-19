import { api } from './client'
import type { AttributeGroup, Category, Product, ProductList } from './types'

const PAGE_SIZE = 12

export interface ProductFilters {
  q: string
  categoryId: number
  minPrice: number
  maxPrice: number
  attributeIds: number[]
  sort: string
  page: number
}

export function getCategories(): Promise<Category[]> {
  return api.get('/catalog/categories')
}

export function getAttributes(): Promise<AttributeGroup[]> {
  return api.get('/catalog/attributes')
}

export function getProducts(filters: ProductFilters): Promise<ProductList> {
  const params = new URLSearchParams()
  if (filters.q) params.set('q', filters.q)
  if (filters.categoryId) params.set('categoryId', String(filters.categoryId))
  if (filters.minPrice) params.set('minPrice', String(filters.minPrice))
  if (filters.maxPrice) params.set('maxPrice', String(filters.maxPrice))
  if (filters.attributeIds.length > 0) params.set('attributeIds', filters.attributeIds.join(','))
  params.set('sort', filters.sort)
  params.set('page', String(filters.page))
  params.set('size', String(PAGE_SIZE))
  return api.get('/catalog/products?' + params.toString())
}

export function getProduct(id: number): Promise<Product> {
  return api.get('/catalog/products/' + id)
}
