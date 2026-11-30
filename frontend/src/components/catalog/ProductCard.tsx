import { Link } from 'react-router-dom'
import type { Product } from '../../api/types'
import { formatPrice } from '../../utils/format'

function ProductCard({ product }: { product: Product }) {
  const inStock = product.available > 0

  const specs = product.attributes
    .filter((attr) => attr.name !== 'Boja')
    .map((attr) => attr.value)
    .join(' · ')

  return (
    <Link
      to={`/proizvod/${product.id}`}
      className="group border border-line rounded-lg overflow-hidden flex flex-col hover:border-ink transition-colors"
    >
      <div className="aspect-[4/3] bg-surface flex items-center justify-center">
        {product.imageUrl ? (
          <img src={product.imageUrl} alt={product.name} className="h-full w-full object-contain p-4" />
        ) : (
          <span className="text-muted text-sm">Nema slike</span>
        )}
      </div>

      <div className="p-4 flex flex-col gap-1 flex-1">
        <h3 className="font-medium leading-snug group-hover:underline">{product.name}</h3>
        {specs && <p className="text-xs text-muted">{specs}</p>}

        <div className="mt-auto pt-3 flex items-end justify-between">
          <span className="text-lg font-bold">{formatPrice(product.price)}</span>
          <span className={'text-xs ' + (inStock ? 'text-green-700' : 'text-red-600')}>
            {inStock ? 'Na stanju' : 'Nema na stanju'}
          </span>
        </div>
      </div>
    </Link>
  )
}

export default ProductCard
