import { useState } from 'react'
import { Link } from 'react-router-dom'
import { ApiError } from '../api/client'
import type { CartItem } from '../api/types'
import { useCart } from '../hooks/useCart'
import { formatPrice } from '../utils/format'

function CartPage() {
  const { cart, changeQuantity, removeItem } = useCart()
  const [error, setError] = useState('')

  async function handleQuantity(item: CartItem, quantity: number) {
    setError('')
    if (quantity < 1) {
      return
    }
    try {
      await changeQuantity(item.id, quantity)
    } catch (err) {
      if (err instanceof ApiError) {
        setError(err.message)
      } else {
        setError('Količina nije promenjena.')
      }
    }
  }

  async function handleRemove(item: CartItem) {
    setError('')
    try {
      await removeItem(item.id)
    } catch {
      setError('Proizvod nije uklonjen iz korpe.')
    }
  }

  if (!cart) {
    return <p className="text-muted">Učitavanje...</p>
  }

  if (cart.items.length === 0) {
    return (
      <div className="text-center py-16">
        <h1 className="text-2xl font-bold">Korpa je prazna</h1>
        <p className="text-muted mt-2">Pogledajte katalog i dodajte nešto u korpu.</p>
        <Link to="/katalog" className="inline-block mt-6 bg-accent hover:bg-accent-dark text-white px-4 py-2 rounded">
          Idi na katalog
        </Link>
      </div>
    )
  }

  return (
    <div>
      <h1 className="text-2xl font-bold mb-6">Korpa</h1>

      {error && (
        <p className="mb-4 text-sm text-red-600 bg-red-50 border border-red-200 rounded px-3 py-2">{error}</p>
      )}

      <div className="grid gap-8 md:grid-cols-[1fr_300px]">
        <div className="flex flex-col">
          {cart.items.map((item) => (
            <div key={item.id} className="flex gap-4 py-4 border-b border-line">
              <div className="w-24 h-24 bg-surface rounded flex items-center justify-center shrink-0">
                {item.imageUrl ? (
                  <img src={item.imageUrl} alt={item.name} className="h-full w-full object-contain p-2" />
                ) : (
                  <span className="text-xs text-muted">Nema slike</span>
                )}
              </div>

              <div className="flex-1">
                <Link to={'/proizvod/' + item.productId} className="font-medium hover:underline">
                  {item.name}
                </Link>
                <p className="text-sm text-muted mt-1">{formatPrice(item.price)} po komadu</p>

                <div className="flex items-center gap-4 mt-3">
                  <div className="flex items-center border border-line rounded text-sm">
                    <button onClick={() => handleQuantity(item, item.quantity - 1)} className="px-3 py-1 hover:bg-surface">
                      −
                    </button>
                    <span className="w-8 text-center">{item.quantity}</span>
                    <button onClick={() => handleQuantity(item, item.quantity + 1)} className="px-3 py-1 hover:bg-surface">
                      +
                    </button>
                  </div>
                  <button onClick={() => handleRemove(item)} className="text-sm text-muted underline hover:text-ink">
                    Ukloni
                  </button>
                </div>
              </div>

              <p className="font-bold">{formatPrice(item.amount)}</p>
            </div>
          ))}
        </div>

        <div className="border border-line rounded-lg p-5 h-fit">
          <h2 className="font-semibold mb-4">Pregled</h2>
          <div className="flex justify-between text-sm">
            <span className="text-muted">Proizvodi</span>
            <span>{formatPrice(cart.subtotal)}</span>
          </div>
          <div className="flex justify-between text-sm mt-2">
            <span className="text-muted">Dostava</span>
            <span>{formatPrice(cart.shippingFee)}</span>
          </div>
          <div className="flex justify-between font-bold text-lg mt-4 pt-4 border-t border-line">
            <span>Ukupno</span>
            <span>{formatPrice(cart.total)}</span>
          </div>

          <Link
            to="/porudzbina"
            className="block text-center mt-5 bg-accent hover:bg-accent-dark text-white font-medium py-2.5 rounded"
          >
            Nastavi na poručivanje
          </Link>
          <Link to="/katalog" className="block text-center mt-3 text-sm text-muted underline hover:text-ink">
            Nastavi kupovinu
          </Link>
        </div>
      </div>
    </div>
  )
}

export default CartPage
