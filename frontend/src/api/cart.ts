import { api, ApiError } from './client'
import type { Cart, CartItem } from './types'
import { mockProducts } from '../mocks/catalog'

const USE_MOCK = import.meta.env.VITE_USE_MOCK !== 'false'
const SHIPPING_FEE = 490

interface SavedItem {
  productId: number
  quantity: number
}

function wait(ms: number) {
  return new Promise((resolve) => setTimeout(resolve, ms))
}

function loadSavedItems(): SavedItem[] {
  const text = localStorage.getItem('mockCart')
  if (text) {
    return JSON.parse(text)
  }
  return []
}

function saveItems(items: SavedItem[]) {
  localStorage.setItem('mockCart', JSON.stringify(items))
}

function buildMockCart(): Cart {
  const saved = loadSavedItems()
  const items: CartItem[] = []
  let subtotal = 0

  for (const s of saved) {
    const product = mockProducts.find((p) => p.id === s.productId)
    if (product) {
      const amount = product.price * s.quantity
      items.push({
        id: product.id,
        productId: product.id,
        name: product.name,
        imageUrl: product.imageUrl,
        price: product.price,
        quantity: s.quantity,
        available: product.available,
        amount: amount,
      })
      subtotal = subtotal + amount
    }
  }

  let shippingFee = 0
  if (items.length > 0) {
    shippingFee = SHIPPING_FEE
  }

  return {
    items: items,
    subtotal: subtotal,
    shippingFee: shippingFee,
    total: subtotal + shippingFee,
  }
}

function getAvailable(productId: number) {
  const product = mockProducts.find((p) => p.id === productId)
  if (product) {
    return product.available
  }
  return 0
}

export async function getCart(): Promise<Cart> {
  if (!USE_MOCK) {
    return api.get('/cart')
  }
  await wait(150)
  return buildMockCart()
}

export async function addToCart(productId: number, quantity: number): Promise<Cart> {
  if (!USE_MOCK) {
    return api.post('/cart/items', { productId: productId, quantity: quantity })
  }
  await wait(200)

  const saved = loadSavedItems()
  const existing = saved.find((s) => s.productId === productId)

  let newQuantity = quantity
  if (existing) {
    newQuantity = existing.quantity + quantity
  }

  if (newQuantity > getAvailable(productId)) {
    throw new ApiError(409, 'Nema dovoljno proizvoda na stanju.', {})
  }

  if (existing) {
    existing.quantity = newQuantity
  } else {
    saved.push({ productId: productId, quantity: quantity })
  }

  saveItems(saved)
  return buildMockCart()
}

export async function updateCartItem(itemId: number, quantity: number): Promise<Cart> {
  if (!USE_MOCK) {
    return api.patch('/cart/items/' + itemId, { quantity: quantity })
  }
  await wait(150)

  if (quantity > getAvailable(itemId)) {
    throw new ApiError(409, 'Nema dovoljno proizvoda na stanju.', {})
  }

  const saved = loadSavedItems()
  for (const s of saved) {
    if (s.productId === itemId) {
      s.quantity = quantity
    }
  }

  saveItems(saved)
  return buildMockCart()
}

export async function removeCartItem(itemId: number): Promise<Cart> {
  if (!USE_MOCK) {
    return api.delete('/cart/items/' + itemId)
  }
  await wait(150)

  const saved = loadSavedItems()
  const left = saved.filter((s) => s.productId !== itemId)

  saveItems(left)
  return buildMockCart()
}
