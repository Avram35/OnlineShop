import { api } from './client'
import type { Category, Product, ProductList } from './types'
import { mockCategories, mockProducts } from '../mocks/catalog'

const USE_MOCK = import.meta.env.VITE_USE_MOCK !== 'false'
const PAGE_SIZE = 12

export interface ProductFilters {
  q: string
  categoryId: number
  minPrice: number
  maxPrice: number
  sort: string
  page: number
}

function wait(ms: number) {
  return new Promise((resolve) => setTimeout(resolve, ms))
}

function getCategoryIds(id: number) {
  const ids: number[] = []
  for (const c of mockCategories) {
    if (c.id === id) {
      ids.push(c.id)
      for (const child of c.children) {
        ids.push(child.id)
      }
    }
    for (const child of c.children) {
      if (child.id === id) {
        ids.push(child.id)
      }
    }
  }
  return ids
}

export async function getCategories(): Promise<Category[]> {
  if (!USE_MOCK) {
    return api.get('/catalog/categories')
  }
  await wait(150)
  return mockCategories
}

export async function getProducts(filters: ProductFilters): Promise<ProductList> {
  if (!USE_MOCK) {
    const params = new URLSearchParams()
    if (filters.q) params.set('q', filters.q)
    if (filters.categoryId) params.set('categoryId', String(filters.categoryId))
    if (filters.minPrice) params.set('minPrice', String(filters.minPrice))
    if (filters.maxPrice) params.set('maxPrice', String(filters.maxPrice))
    params.set('sort', filters.sort)
    params.set('page', String(filters.page))
    params.set('size', String(PAGE_SIZE))
    return api.get('/catalog/products?' + params.toString())
  }

  await wait(300)
  let result = mockProducts

  if (filters.q) {
    const text = filters.q.toLowerCase()
    result = result.filter((p) => p.name.toLowerCase().includes(text))
  }

  if (filters.categoryId) {
    const ids = getCategoryIds(filters.categoryId)
    result = result.filter((p) => ids.includes(p.categoryId))
  }

  if (filters.minPrice) {
    result = result.filter((p) => p.price >= filters.minPrice)
  }
  if (filters.maxPrice) {
    result = result.filter((p) => p.price <= filters.maxPrice)
  }

  const sorted = [...result]
  if (filters.sort === 'price,asc') {
    sorted.sort((a, b) => a.price - b.price)
  } else if (filters.sort === 'price,desc') {
    sorted.sort((a, b) => b.price - a.price)
  } else {
    sorted.sort((a, b) => a.name.localeCompare(b.name))
  }

  const start = filters.page * PAGE_SIZE
  const items = sorted.slice(start, start + PAGE_SIZE)

  return {
    items: items,
    page: filters.page,
    size: PAGE_SIZE,
    totalItems: sorted.length,
    totalPages: Math.ceil(sorted.length / PAGE_SIZE),
  }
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
