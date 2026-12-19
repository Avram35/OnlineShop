import { useEffect, useState } from 'react'
import { useSearchParams } from 'react-router-dom'
import { getAttributes, getCategories, getProducts } from '../api/catalog'
import { ApiError } from '../api/client'
import type { AttributeGroup, Category, ProductListItem } from '../api/types'
import ProductCard from '../components/catalog/ProductCard'
import Dropdown from '../components/ui/Dropdown'

function parseIds(text: string) {
  const ids: number[] = []
  if (text === '') {
    return ids
  }
  for (const part of text.split(',')) {
    ids.push(Number(part))
  }
  return ids
}

function getErrorText(err: unknown) {
  if (err instanceof ApiError) {
    const messages = Object.values(err.fields)
    if (messages.length > 0) {
      return messages[0]
    }
  }
  return 'Proizvodi trenutno ne mogu da se učitaju.'
}

function CatalogPage() {
  const [params, setParams] = useSearchParams()

  const q = params.get('q') || ''
  const categoryId = Number(params.get('categoryId'))
  const minPrice = Number(params.get('minPrice'))
  const maxPrice = Number(params.get('maxPrice'))
  const sort = params.get('sort') || 'name,asc'
  const attributeText = params.get('attributeIds') || ''
  const attributeIds = parseIds(attributeText)

  const [categories, setCategories] = useState<Category[]>([])
  const [attributes, setAttributes] = useState<AttributeGroup[]>([])
  const [products, setProducts] = useState<ProductListItem[]>([])
  const [page, setPage] = useState(0)
  const [totalPages, setTotalPages] = useState(0)
  const [totalItems, setTotalItems] = useState(0)
  const [loading, setLoading] = useState(true)
  const [loadingMore, setLoadingMore] = useState(false)
  const [error, setError] = useState('')

  const [minInput, setMinInput] = useState(params.get('minPrice') || '')
  const [maxInput, setMaxInput] = useState(params.get('maxPrice') || '')
  const [priceError, setPriceError] = useState('')
  const [showFilters, setShowFilters] = useState(false)

  useEffect(() => {
    getCategories()
      .then((data) => setCategories(data))
      .catch(() => setCategories([]))
    getAttributes()
      .then((data) => setAttributes(data))
      .catch(() => setAttributes([]))
  }, [])

  useEffect(() => {
    getProducts({
      q: q,
      categoryId: categoryId,
      minPrice: minPrice,
      maxPrice: maxPrice,
      attributeIds: parseIds(attributeText),
      sort: sort,
      page: 0,
    })
      .then((data) => {
        setProducts(data.items)
        setPage(0)
        setTotalPages(data.totalPages)
        setTotalItems(data.totalItems)
        setError('')
        setLoading(false)
      })
      .catch((err) => {
        setError(getErrorText(err))
        setLoading(false)
      })
  }, [q, categoryId, minPrice, maxPrice, attributeText, sort])

  function changeParams(newParams: URLSearchParams) {
    if (newParams.toString() === params.toString()) {
      return
    }
    setLoading(true)
    setParams(newParams)
  }

  async function loadMore() {
    setLoadingMore(true)
    try {
      const data = await getProducts({
        q: q,
        categoryId: categoryId,
        minPrice: minPrice,
        maxPrice: maxPrice,
        attributeIds: attributeIds,
        sort: sort,
        page: page + 1,
      })
      setProducts([...products, ...data.items])
      setPage(page + 1)
    } catch (err) {
      setError(getErrorText(err))
    }
    setLoadingMore(false)
  }

  function setParam(name: string, value: string) {
    const newParams = new URLSearchParams(params)
    if (value === '') {
      newParams.delete(name)
    } else {
      newParams.set(name, value)
    }
    changeParams(newParams)
  }

  function applyPrice() {
    setPriceError('')
    if (Number(minInput) < 0 || Number(maxInput) < 0) {
      setPriceError('Cena ne može biti negativna.')
      return
    }
    if (minInput && maxInput && Number(minInput) > Number(maxInput)) {
      setPriceError('Cena od ne može biti veća od cene do.')
      return
    }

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
    changeParams(newParams)
  }

  function toggleAttribute(id: number) {
    let newIds: number[]
    if (attributeIds.includes(id)) {
      newIds = attributeIds.filter((x) => x !== id)
    } else {
      newIds = [...attributeIds, id]
    }
    setParam('attributeIds', newIds.join(','))
  }

  function chooseCategory(id: string) {
    setParam('categoryId', id)
    setShowFilters(false)
  }

  function resetFilters() {
    setMinInput('')
    setMaxInput('')
    setPriceError('')
    changeParams(new URLSearchParams())
  }

  function getCategoryClass(id: number) {
    if (categoryId === id) {
      return 'font-semibold text-ink'
    }
    return 'text-muted hover:text-ink'
  }

  let selectedCategory = null
  for (const c of categories) {
    if (c.id === categoryId) {
      selectedCategory = c
    }
    for (const child of c.children) {
      if (child.id === categoryId) {
        selectedCategory = child
      }
    }
  }

  return (
    <div className="grid gap-8 md:grid-cols-[220px_1fr]">
      <button
        onClick={() => setShowFilters(!showFilters)}
        className="md:hidden border border-ink rounded py-2 text-sm font-medium"
      >
        {showFilters ? 'Sakrij kategorije i filtere' : 'Kategorije i filteri'}
      </button>

      <aside className={(showFilters ? 'flex' : 'hidden') + ' md:flex flex-col gap-6 text-sm'}>
        <div>
          <h2 className="font-semibold mb-2">Kategorije</h2>
          <ul className="flex flex-col gap-1">
            <li>
              <button onClick={() => chooseCategory('')} className={getCategoryClass(0)}>
                Sve kategorije
              </button>
            </li>
            {categories.map((c) => (
              <li key={c.id}>
                <button onClick={() => chooseCategory(String(c.id))} className={getCategoryClass(c.id)}>
                  {c.name}
                </button>
                <ul className="ml-3 mt-1 flex flex-col gap-1">
                  {c.children.map((child) => (
                    <li key={child.id}>
                      <button
                        onClick={() => chooseCategory(String(child.id))}
                        className={getCategoryClass(child.id)}
                      >
                        {child.name}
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
          {priceError && <p className="text-red-600 text-xs mt-1">{priceError}</p>}
          <button
            onClick={applyPrice}
            className="mt-2 w-full border border-ink rounded py-1.5 hover:bg-ink hover:text-white"
          >
            Primeni
          </button>
        </div>

        {attributes.map((group) => (
          <div key={group.name}>
            <h2 className="font-semibold mb-2">{group.name}</h2>
            <ul className="flex flex-col gap-1">
              {group.values.map((v) => (
                <li key={v.id}>
                  <label className="flex items-center gap-2 cursor-pointer">
                    <input
                      type="checkbox"
                      checked={attributeIds.includes(v.id)}
                      onChange={() => toggleAttribute(v.id)}
                    />
                    {v.value}
                  </label>
                </li>
              ))}
            </ul>
          </div>
        ))}

        <button onClick={resetFilters} className="text-left text-muted underline hover:text-ink">
          Poništi filtere
        </button>
      </aside>

      <section>
        <div className="flex flex-wrap items-center justify-between gap-3 mb-5">
          <div>
            <h1 className="text-2xl font-bold">{selectedCategory ? selectedCategory.name : 'Svi proizvodi'}</h1>
            {!loading && <p className="text-sm text-muted">{totalItems} proizvoda</p>}
          </div>

          <div className="flex items-center gap-3">
            <input
              type="search"
              maxLength={100}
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
                { value: 'name,asc', label: 'Nazivu A–Š' },
                { value: 'price,asc', label: 'Najnižoj ceni' },
                { value: 'price,desc', label: 'Najvišoj ceni' },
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

        {!loading && page + 1 < totalPages && (
          <div className="text-center mt-8">
            <button
              onClick={loadMore}
              disabled={loadingMore}
              className="border border-ink rounded px-6 py-2 text-sm hover:bg-ink hover:text-white disabled:opacity-60"
            >
              {loadingMore ? 'Učitavanje...' : 'Prikaži još'}
            </button>
          </div>
        )}
      </section>
    </div>
  )
}

export default CatalogPage
