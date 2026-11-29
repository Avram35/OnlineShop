import { useEffect, useState } from 'react'
import { useSearchParams } from 'react-router-dom'
import { getCategories, getProducts, type SortOption } from '../api/catalog'
import type { Category, Product } from '../api/types'
import ProductCard from '../components/catalog/ProductCard'
import Dropdown from '../components/ui/Dropdown'

// KAT-01 pregled po kategorijama, KAT-04 pretraga, filteri i sortiranje.
// Filteri se cuvaju u adresi (?kategorija=1&sort=cena_rastuce), pa link moze da se posalje nekom
// i rade dugmad Nazad/Napred u browseru.
function CatalogPage() {
  const [params, setParams] = useSearchParams()

  const q = params.get('q') ?? ''
  const kategorija = params.get('kategorija') ? Number(params.get('kategorija')) : undefined
  const min = params.get('min') ? Number(params.get('min')) : undefined
  const max = params.get('max') ? Number(params.get('max')) : undefined
  const sort = (params.get('sort') as SortOption) ?? 'naziv'

  const [categories, setCategories] = useState<Category[]>([])
  const [products, setProducts] = useState<Product[]>([])
  // kljuc filtera za koje su proizvodi ucitani; dok se ne poklopi sa trenutnim, prikazujemo "Ucitavanje"
  const [loadedFor, setLoadedFor] = useState<string | null>(null)
  const [error, setError] = useState('')

  // polja za cenu: kucamo slobodno, a u adresu idu tek na "Primeni"
  const [minInput, setMinInput] = useState(params.get('min') ?? '')
  const [maxInput, setMaxInput] = useState(params.get('max') ?? '')

  const filtersKey = params.toString()
  const loading = loadedFor !== filtersKey

  useEffect(() => {
    getCategories().then(setCategories).catch(() => setCategories([]))
  }, [])

  useEffect(() => {
    let cancelled = false // ako korisnik brzo promeni filter, stari odgovor ignorisemo

    getProducts({ q, kategorija, min, max, sort })
      .then((result) => {
        if (!cancelled) {
          setProducts(result)
          setError('')
          setLoadedFor(filtersKey)
        }
      })
      .catch(() => {
        if (!cancelled) {
          setError('Proizvodi trenutno ne mogu da se učitaju.')
          setLoadedFor(filtersKey)
        }
      })

    return () => {
      cancelled = true
    }
  }, [filtersKey, q, kategorija, min, max, sort])

  // menja jedan parametar u adresi, ostale cuva
  function setParam(name: string, value: string) {
    const next = new URLSearchParams(params)
    if (value === '') {
      next.delete(name)
    } else {
      next.set(name, value)
    }
    setParams(next)
  }

  function applyPrice() {
    const next = new URLSearchParams(params)
    if (minInput) next.set('min', minInput)
    else next.delete('min')
    if (maxInput) next.set('max', maxInput)
    else next.delete('max')
    setParams(next)
  }

  function resetFilters() {
    setMinInput('')
    setMaxInput('')
    setParams(new URLSearchParams())
  }

  const topCategories = categories.filter((c) => c.roditeljId === null)
  const selectedCategory = categories.find((c) => c.id === kategorija)

  return (
    <div className="grid gap-8 md:grid-cols-[220px_1fr]">
      {/* ---------- filteri ---------- */}
      <aside className="flex flex-col gap-6 text-sm">
        <div>
          <h2 className="font-semibold mb-2">Kategorije</h2>
          <ul className="flex flex-col gap-1">
            <li>
              <button
                onClick={() => setParam('kategorija', '')}
                className={!kategorija ? 'font-semibold text-ink' : 'text-muted hover:text-ink'}
              >
                Sve kategorije
              </button>
            </li>
            {topCategories.map((c) => (
              <li key={c.id}>
                <button
                  onClick={() => setParam('kategorija', String(c.id))}
                  className={kategorija === c.id ? 'font-semibold text-ink' : 'text-muted hover:text-ink'}
                >
                  {c.naziv}
                </button>
                {/* potkategorije */}
                <ul className="ml-3 mt-1 flex flex-col gap-1">
                  {categories
                    .filter((sub) => sub.roditeljId === c.id)
                    .map((sub) => (
                      <li key={sub.id}>
                        <button
                          onClick={() => setParam('kategorija', String(sub.id))}
                          className={kategorija === sub.id ? 'font-semibold text-ink' : 'text-muted hover:text-ink'}
                        >
                          {sub.naziv}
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

      {/* ---------- lista ---------- */}
      <section>
        <div className="flex flex-wrap items-center justify-between gap-3 mb-5">
          <div>
            <h1 className="text-2xl font-bold">{selectedCategory ? selectedCategory.naziv : 'Svi proizvodi'}</h1>
            {!loading && <p className="text-sm text-muted">{products.length} proizvoda</p>}
          </div>

          <div className="flex items-center gap-3">
            <input
              type="search"
              placeholder="Pretraga po nazivu"
              defaultValue={q}
              onChange={(e) => {
                // klik na iks isprazni polje - tada odmah ponisti pretragu
                if (e.target.value === '') setParam('q', '')
              }}
              onKeyDown={(e) => {
                if (e.key === 'Enter') setParam('q', e.currentTarget.value.trim())
              }}
              className="border border-line rounded px-3 py-1.5 text-sm w-48"
            />
            <Dropdown
              label="Sortiraj:"
              value={sort}
              onChange={(value) => setParam('sort', value)}
              options={[
                { value: 'naziv', label: 'Nazivu A–Š' },
                { value: 'cena_rastuce', label: 'Najnižoj ceni' },
                { value: 'cena_opadajuce', label: 'Najvišoj ceni' },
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
