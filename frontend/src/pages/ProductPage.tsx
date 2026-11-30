import { useEffect, useState } from 'react'
import { Link, useParams } from 'react-router-dom'
import { getProduct } from '../api/catalog'
import type { Product } from '../api/types'
import { formatPrice } from '../utils/format'

function ProductPage() {
  const { id } = useParams()

  const [product, setProduct] = useState<Product | null>(null)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  const [quantity, setQuantity] = useState(1)

  useEffect(() => {
    getProduct(Number(id))
      .then((data) => {
        setProduct(data)
        setLoading(false)
      })
      .catch(() => {
        setError('Proizvod nije pronađen.')
        setLoading(false)
      })
  }, [id])

  if (loading) {
    return <p className="text-muted">Učitavanje...</p>
  }

  if (error || !product) {
    return (
      <div>
        <p className="text-red-600">{error}</p>
        <Link to="/katalog" className="underline mt-2 inline-block">
          Nazad na katalog
        </Link>
      </div>
    )
  }

  const inStockCount = product.available
  const inStock = inStockCount > 0

  function decrease() {
    if (quantity > 1) {
      setQuantity(quantity - 1)
    }
  }

  function increase() {
    if (quantity < inStockCount) {
      setQuantity(quantity + 1)
    }
  }

  return (
    <div>
      <Link to="/katalog" className="text-sm text-muted hover:text-ink">
        ← Nazad na katalog
      </Link>

      <div className="grid gap-10 md:grid-cols-2 mt-4">
        <div className="aspect-square bg-surface rounded-lg flex items-center justify-center">
          {product.imageUrl ? (
            <img src={product.imageUrl} alt={product.name} className="h-full w-full object-contain p-8" />
          ) : (
            <span className="text-muted">Nema slike</span>
          )}
        </div>

        <div>
          <h1 className="text-3xl font-bold">{product.name}</h1>
          <p className="text-3xl font-bold mt-4">{formatPrice(product.price)}</p>
          <p className="text-sm text-muted">Cena sa PDV-om</p>

          <p className={'mt-4 text-sm font-medium ' + (inStock ? 'text-green-700' : 'text-red-600')}>
            {inStock ? 'Na stanju' : 'Nema na stanju'}
          </p>

          {inStock && (
            <div className="flex items-center gap-4 mt-6">
              <div className="flex items-center border border-line rounded">
                <button onClick={decrease} className="px-3 py-2 hover:bg-surface">
                  −
                </button>
                <span className="w-10 text-center">{quantity}</span>
                <button onClick={increase} className="px-3 py-2 hover:bg-surface">
                  +
                </button>
              </div>

              <button className="flex-1 bg-accent text-white font-medium rounded py-2.5 hover:bg-accent-dark">
                Dodaj u korpu
              </button>
            </div>
          )}

          <div className="mt-8 text-sm text-muted border-t border-line pt-4">
            <p>Dostava 2-4 radna dana</p>
            <p>Povraćaj u roku od 14 dana</p>
          </div>
        </div>
      </div>

      {product.description && (
        <div className="mt-12">
          <h2 className="text-xl font-semibold mb-3">Opis</h2>
          <p className="text-muted leading-relaxed">{product.description}</p>
        </div>
      )}

      {product.attributes.length > 0 && (
        <div className="mt-10">
          <h2 className="text-xl font-semibold mb-3">Karakteristike</h2>
          <table className="w-full max-w-xl text-sm">
            <tbody>
              {product.attributes.map((attr) => (
                <tr key={attr.id} className="border-b border-line">
                  <td className="py-2 text-muted w-1/2">{attr.name}</td>
                  <td className="py-2">{attr.value}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </div>
  )
}

export default ProductPage
