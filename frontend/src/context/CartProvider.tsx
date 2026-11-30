import { useEffect, useState } from 'react'
import { addToCart, getCart, removeCartItem, updateCartItem } from '../api/cart'
import type { Cart } from '../api/types'
import { CartContext } from './CartContext'

function CartProvider({ children }: { children: React.ReactNode }) {
  const [cart, setCart] = useState<Cart | null>(null)

  useEffect(() => {
    getCart()
      .then((data) => setCart(data))
      .catch(() => setCart(null))
  }, [])

  let count = 0
  if (cart) {
    for (const item of cart.items) {
      count = count + item.quantity
    }
  }

  async function addItem(productId: number, quantity: number) {
    const data = await addToCart(productId, quantity)
    setCart(data)
  }

  async function changeQuantity(itemId: number, quantity: number) {
    const data = await updateCartItem(itemId, quantity)
    setCart(data)
  }

  async function removeItem(itemId: number) {
    const data = await removeCartItem(itemId)
    setCart(data)
  }

  return (
    <CartContext.Provider value={{ cart, count, addItem, changeQuantity, removeItem }}>
      {children}
    </CartContext.Provider>
  )
}

export default CartProvider
