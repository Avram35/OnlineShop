import { api } from './client'
import type { Category, Product } from './types'
import { mockCategories, mockProducts } from '../mocks/catalog'

const USE_MOCK = import.meta.env.VITE_USE_MOCK !== 'false'

export interface ProductFilters {
  q: string
  category: number
  minPrice: number
  maxPrice: number
  sort: string
}

function wait(ms: number) {
  return new Promise((resolve) => setTimeout(resolve, ms))
}

export async function getCategories(): Promise<Category[]> {
  if (!USE_MOCK) {
    return api.get('/catalog/categories')
  }
  await wait(150)
  return mockCategories
}

export async function getProducts(filters: ProductFilters): Promise<Product[]> {
  if (!USE_MOCK) {
    const params = new URLSearchParams()
    if (filters.q) params.set('q', filters.q)
    if (filters.category) params.set('category', String(filters.category))
    if (filters.minPrice) params.set('minPrice', String(filters.minPrice))
    if (filters.maxPrice) params.set('maxPrice', String(filters.maxPrice))
    params.set('sort', filters.sort)
    return api.get('/catalog/products?' + params.toString())
  }

  await wait(300)
  let result = mockProducts

  if (filters.q) {
    const text = filters.q.toLowerCase()
    result = result.filter((p) => p.name.toLowerCase().includes(text))
  }

  if (filters.category) {
    const ids: number[] = []
    for (const c of mockCategories) {
      if (c.id === filters.category || c.parentId === filters.category) {
        ids.push(c.id)
      }
    }
    result = result.filter((p) => ids.includes(p.categoryId))
  }

  if (filters.minPrice) {
    result = result.filter((p) => p.price >= filters.minPrice)
  }
  if (filters.maxPrice) {
    result = result.filter((p) => p.price <= filters.maxPrice)
  }

  const sorted = [...result]
  if (filters.sort === 'price_asc') {
    sorted.sort((a, b) => a.price - b.price)
  } else if (filters.sort === 'price_desc') {
    sorted.sort((a, b) => b.price - a.price)
  } else {
    sorted.sort((a, b) => a.name.localeCompare(b.name))
  }

  return sorted
}

export async function getProduct(id: number): Promise<Product> {
  if (!USE_MOCK) {
    return api.get('/catalog/products/' + id)
  }
  await wait(200)
  const product = mockProducts.find((p) => p.id === id)
  if (!product) {
    throw new Error('Proizvod ne postoji.')
  }
  return product
}
