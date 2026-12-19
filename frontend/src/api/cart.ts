import { api } from './client'
import type { Cart } from './types'

export function getCart(): Promise<Cart> {
  return api.get('/cart')
}

export function addToCart(productId: number, quantity: number): Promise<Cart> {
  return api.post('/cart/items', { productId: productId, quantity: quantity })
}

export function updateCartItem(itemId: number, quantity: number): Promise<Cart> {
  return api.patch('/cart/items/' + itemId, { quantity: quantity })
}

export function removeCartItem(itemId: number): Promise<Cart> {
  return api.delete('/cart/items/' + itemId)
}
