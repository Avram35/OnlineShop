import { api } from './client'
import type { Category, Product } from './types'
import { mockCategories, mockProducts } from '../mocks/catalog'

const USE_MOCK = import.meta.env.VITE_USE_MOCK !== 'false'

export interface ProductFilters {
  q: string
  kategorija: number
  min: number
  max: number
  sort: string
}

function wait(ms: number) {
  return new Promise((resolve) => setTimeout(resolve, ms))
}

export async function getCategories(): Promise<Category[]> {
  if (!USE_MOCK) {
    return api.get('/katalog/kategorije')
  }
  await wait(150)
  return mockCategories
}

export async function getProducts(filters: ProductFilters): Promise<Product[]> {
  if (!USE_MOCK) {
    const params = new URLSearchParams()
    if (filters.q) params.set('q', filters.q)
    if (filters.kategorija) params.set('kategorija', String(filters.kategorija))
    if (filters.min) params.set('min', String(filters.min))
    if (filters.max) params.set('max', String(filters.max))
    params.set('sort', filters.sort)
    return api.get('/katalog/proizvodi?' + params.toString())
  }

  await wait(300)
  let result = mockProducts

  if (filters.q) {
    const text = filters.q.toLowerCase()
    result = result.filter((p) => p.naziv.toLowerCase().includes(text))
  }

  if (filters.kategorija) {
    const ids: number[] = []
    for (const c of mockCategories) {
      if (c.id === filters.kategorija || c.roditeljId === filters.kategorija) {
        ids.push(c.id)
      }
    }
    result = result.filter((p) => ids.includes(p.kategorijaId))
  }

  if (filters.min) {
    result = result.filter((p) => p.cena >= filters.min)
  }
  if (filters.max) {
    result = result.filter((p) => p.cena <= filters.max)
  }

  const sorted = [...result]
  if (filters.sort === 'cena_rastuce') {
    sorted.sort((a, b) => a.cena - b.cena)
  } else if (filters.sort === 'cena_opadajuce') {
    sorted.sort((a, b) => b.cena - a.cena)
  } else {
    sorted.sort((a, b) => a.naziv.localeCompare(b.naziv))
  }

  return sorted
}

export async function getProduct(id: number): Promise<Product> {
  if (!USE_MOCK) {
    return api.get('/katalog/proizvodi/' + id)
  }
  await wait(200)
  const product = mockProducts.find((p) => p.id === id)
  if (!product) {
    throw new Error('Proizvod ne postoji.')
  }
  return product
}
