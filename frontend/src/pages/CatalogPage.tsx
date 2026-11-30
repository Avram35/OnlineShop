import { useEffect, useState } from 'react'
import { useSearchParams } from 'react-router-dom'
import { getCategories, getProducts } from '../api/catalog'
import type { Category, Product } from '../api/types'
import ProductCard from '../components/catalog/ProductCard'
import Dropdown from '../components/ui/Dropdown'

function CatalogPage() {
  const [params, setParams] = useSearchParams()

  const q = params.get('q') || ''
  const category = Number(params.get('category'))
  const minPrice = Number(params.get('minPrice'))
  const maxPrice = Number(params.get('maxPrice'))
  const sort = params.get('sort') || 'name'

  const [categories, setCategories] = useState<Category[]>([])
  const [products, setProducts] = useState<Product[]>([])
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')

  const [minInput, setMinInput] = useState(params.get('minPrice') || '')
  const [maxInput, setMaxInput] = useState(params.get('maxPrice') || '')

  useEffect(() => {
    getCategories()
      .then((data) => setCategories(data))
      .catch(() => setCategories([]))
  }, [])

  useEffect(() => {
    getProducts({ q: q, category: category, minPrice: minPrice, maxPrice: maxPrice, sort: sort })
      .then((data) => {
        setProducts(data)
        setError('')
        setLoading(false)
      })
      .catch(() => {
        setError('Proizvodi trenutno ne mogu da se učitaju.')
        setLoading(false)
      })
  }, [q, category, minPrice, maxPrice, sort])

  function setParam(name: string, value: string) {
    const newParams = new URLSearchParams(params)
    if (value === '') {
      newParams.delete(name)
    } else {
      newParams.set(name, value)
    }
    setLoading(true)
    setParams(newParams)
  }

  function applyPrice() {
    const newParams = new URLSearchParams(params)
    if (minInput) {
      newParams.set('minPrice', minInput)
    } else {
      newParams.delete('minPrice')
    }
    if (maxInput) {
      newParams.set('maxPrice', maxInput)
    } else {
      newParams.delete('maxPrice')
    }
    setLoading(true)
    setParams(newParams)
  }

  function resetFilters() {
    setMinInput('')
    setMaxInput('')
    setLoading(true)
    setParams(new URLSearchParams())
  }

  function getCategoryClass(id: number) {
    if (category === id) {
      return 'font-semibold text-ink'
    }
    return 'text-muted hover:text-ink'
  }

  const mainCategories = categories.filter((c) => c.parentId === null)
  const selectedCategory = categories.find((c) => c.id === category)

  return (
    <div className="grid gap-8 md:grid-cols-[220px_1fr]">
      <aside className="flex flex-col gap-6 text-sm">
        <div>
          <h2 className="font-semibold mb-2">Kategorije</h2>
          <ul className="flex flex-col gap-1">
            <li>
              <button onClick={() => setParam('category', '')} className={getCategoryClass(0)}>
                Sve kategorije
              </button>
            </li>
            {mainCategories.map((c) => (
              <li key={c.id}>
                <button onClick={() => setParam('category', String(c.id))} className={getCategoryClass(c.id)}>
                  {c.name}
                </button>
                <ul className="ml-3 mt-1 flex flex-col gap-1">
                  {categories
                    .filter((sub) => sub.parentId === c.id)
                    .map((sub) => (
                      <li key={sub.id}>
                        <button
                          onClick={() => setParam('category', String(sub.id))}
                          className={getCategoryClass(sub.id)}
                        >
                          {sub.name}
                        </button>
                      </li>
                    ))}
                </ul>
              </li>
            ))}
          </ul>
        </div>

        <div>
          <h2 className="font-semibold mb-2">Cena (RSD)</h2>
          <div className="flex items-center gap-2">
            <input
              type="number"
              min={0}
              placeholder="od"
              value={minInput}
              onChange={(e) => setMinInput(e.target.value)}
              className="w-full border border-line rounded px-2 py-1.5"
            />
            <span className="text-muted">–</span>
            <input
              type="number"
              min={0}
              placeholder="do"
              value={maxInput}
              onChange={(e) => setMaxInput(e.target.value)}
              className="w-full border border-line rounded px-2 py-1.5"
            />
          </div>
          <button
            onClick={applyPrice}
            className="mt-2 w-full border border-ink rounded py-1.5 hover:bg-ink hover:text-white"
          >
            Primeni
          </button>
        </div>

        <button onClick={resetFilters} className="text-left text-muted underline hover:text-ink">
          Poništi filtere
        </button>
      </aside>

      <section>
        <div className="flex flex-wrap items-center justify-between gap-3 mb-5">
          <div>
            <h1 className="text-2xl font-bold">{selectedCategory ? selectedCategory.name : 'Svi proizvodi'}</h1>
            {!loading && <p className="text-sm text-muted">{products.length} proizvoda</p>}
          </div>

          <div className="flex items-center gap-3">
            <input
              type="search"
              placeholder="Pretraga po nazivu"
              defaultValue={q}
              onChange={(e) => {
                if (e.target.value === '') {
                  setParam('q', '')
                }
              }}
              onKeyDown={(e) => {
                if (e.key === 'Enter') {
                  setParam('q', e.currentTarget.value.trim())
                }
              }}
              className="border border-line rounded px-3 py-1.5 text-sm w-48"
            />
            <Dropdown
              label="Sortiraj:"
              value={sort}
              onChange={(value) => setParam('sort', value)}
              options={[
                { value: 'name', label: 'Nazivu A–Š' },
                { value: 'price_asc', label: 'Najnižoj ceni' },
                { value: 'price_desc', label: 'Najvišoj ceni' },
              ]}
            />
          </div>
        </div>

        {loading && <p className="text-muted">Učitavanje...</p>}

        {!loading && error && <p className="text-red-600">{error}</p>}

        {!loading && !error && products.length === 0 && (
          <p className="text-muted">Nema proizvoda za izabrane filtere.</p>
        )}

        {!loading && !error && products.length > 0 && (
          <div className="grid gap-4 grid-cols-2 lg:grid-cols-3">
            {products.map((p) => (
              <ProductCard key={p.id} product={p} />
            ))}
          </div>
        )}
      </section>
    </div>
  )
}

export default CatalogPage
