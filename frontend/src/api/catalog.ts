import { api } from './client'
import type { Category, Product } from './types'
import { mockCategories, mockProducts } from '../mocks/catalog'

// Dok backend ne proradi koristimo mock podatke.
// U .env.local stavi VITE_USE_MOCK=false i ide se na pravi API.
const USE_MOCK = import.meta.env.VITE_USE_MOCK !== 'false'

export type SortOption = 'naziv' | 'cena_rastuce' | 'cena_opadajuce'

export interface ProductFilters {
  q?: string // pretraga po nazivu
  kategorija?: number
  min?: number
  max?: number
  sort?: SortOption
}

// mala pauza da se vidi "Ucitavanje..." kao sa pravim serverom
function wait(ms: number) {
  return new Promise((resolve) => setTimeout(resolve, ms))
}

export async function getCategories(): Promise<Category[]> {
  if (!USE_MOCK) {
    return api.get<Category[]>('/katalog/kategorije')
  }
  await wait(150)
  return mockCategories
}

export async function getProducts(filters: ProductFilters): Promise<Product[]> {
  if (!USE_MOCK) {
    const params = new URLSearchParams()
    if (filters.q) params.set('q', filters.q)
    if (filters.kategorija) params.set('kategorija', String(filters.kategorija))
    if (filters.min !== undefined) params.set('min', String(filters.min))
    if (filters.max !== undefined) params.set('max', String(filters.max))
    if (filters.sort) params.set('sort', filters.sort)
    return api.get<Product[]>('/katalog/proizvodi?' + params.toString())
  }

  await wait(300)
  let result = mockProducts

  if (filters.q) {
    const q = filters.q.toLowerCase()
    result = result.filter((p) => p.naziv.toLowerCase().includes(q))
  }

  if (filters.kategorija) {
    // izabrana kategorija + njene potkategorije (npr. Audio -> Slusalice, Zvucnici)
    const ids = mockCategories
      .filter((c) => c.id === filters.kategorija || c.roditeljId === filters.kategorija)
      .map((c) => c.id)
    result = result.filter((p) => ids.includes(p.kategorijaId))
  }

  if (filters.min !== undefined) {
    result = result.filter((p) => p.cena >= filters.min!)
  }
  if (filters.max !== undefined) {
    result = result.filter((p) => p.cena <= filters.max!)
  }

  const sorted = [...result]
  if (filters.sort === 'cena_rastuce') sorted.sort((x, y) => x.cena - y.cena)
  if (filters.sort === 'cena_opadajuce') sorted.sort((x, y) => y.cena - x.cena)
  if (filters.sort === 'naziv') sorted.sort((x, y) => x.naziv.localeCompare(y.naziv, 'sr'))

  return sorted
}

export async function getProduct(id: number): Promise<Product> {
  if (!USE_MOCK) {
    return api.get<Product>('/katalog/proizvodi/' + id)
  }
  await wait(200)
  const product = mockProducts.find((p) => p.id === id)
  if (!product) {
    throw new Error('Proizvod ne postoji.')
  }
  return product
}
