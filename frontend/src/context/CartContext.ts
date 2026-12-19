import { createContext } from 'react'
import type { Cart } from '../api/types'

export interface CartContextValue {
  cart: Cart | null
  count: number
  addItem: (productId: number, quantity: number) => Promise<void>
  changeQuantity: (itemId: number, quantity: number) => Promise<void>
  removeItem: (itemId: number) => Promise<void>
  reloadCart: () => Promise<void>
}

export const CartContext = createContext<CartContextValue | null>(null)
