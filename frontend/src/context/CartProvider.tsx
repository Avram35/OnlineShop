import { useEffect, useState } from 'react'
import { addToCart, getCart, removeCartItem, updateCartItem } from '../api/cart'
import type { Cart } from '../api/types'
import { useAuth } from '../hooks/useAuth'
import { CartContext } from './CartContext'

function CartProvider({ children }: { children: React.ReactNode }) {
  const { user } = useAuth()
  const [cart, setCart] = useState<Cart | null>(null)

  useEffect(() => {
    getCart()
      .then((data) => setCart(data))
      .catch(() => setCart(null))
  }, [user])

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

  async function reloadCart() {
    const data = await getCart()
    setCart(data)
  }

  return (
    <CartContext.Provider value={{ cart, count, addItem, changeQuantity, removeItem, reloadCart }}>
      {children}
    </CartContext.Provider>
  )
}

export default CartProvider
