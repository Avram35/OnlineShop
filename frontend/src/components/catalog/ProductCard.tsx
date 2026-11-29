import { Link } from 'react-router-dom'
import type { Product } from '../../api/types'
import { formatPrice } from '../../utils/format'

function ProductCard({ product }: { product: Product }) {
  const inStock = product.dostupno > 0

  // kratak opis ispod naziva, npr. "8 GB · 256 GB" (bez boje)
  const specs = product.karakteristike
    .filter((k) => k.naziv !== 'Boja')
    .map((k) => k.vrednost)
    .join(' · ')

  return (
    <Link
      to={`/proizvod/${product.id}`}
      className="group border border-line rounded-lg overflow-hidden flex flex-col hover:border-ink transition-colors"
    >
      <div className="aspect-[4/3] bg-surface flex items-center justify-center">
        {product.slikaUrl ? (
          <img src={product.slikaUrl} alt={product.naziv} className="h-full w-full object-contain p-4" />
        ) : (
          <span className="text-muted text-sm">Nema slike</span>
        )}
      </div>

      <div className="p-4 flex flex-col gap-1 flex-1">
        <h3 className="font-medium leading-snug group-hover:underline">{product.naziv}</h3>
        {specs && <p className="text-xs text-muted">{specs}</p>}

        <div className="mt-auto pt-3 flex items-end justify-between">
          <span className="text-lg font-bold">{formatPrice(product.cena)}</span>
          <span className={'text-xs ' + (inStock ? 'text-green-700' : 'text-red-600')}>
            {inStock ? 'Na stanju' : 'Nema na stanju'}
          </span>
        </div>
      </div>
    </Link>
  )
}

export default ProductCard
