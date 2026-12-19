import { useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import { getCategories, getProducts } from '../api/catalog'
import type { Category, ProductListItem } from '../api/types'
import ProductCard from '../components/catalog/ProductCard'

function HomePage() {
  const [categories, setCategories] = useState<Category[]>([])
  const [products, setProducts] = useState<ProductListItem[]>([])
  const [loading, setLoading] = useState(true)

  useEffect(() => {
    getCategories()
      .then((data) => setCategories(data))
      .catch(() => setCategories([]))

    getProducts({ q: '', categoryId: 0, minPrice: 0, maxPrice: 0, attributeIds: [], sort: 'price,desc', page: 0 })
      .then((data) => {
        setProducts(data.items.slice(0, 4))
        setLoading(false)
      })
      .catch(() => {
        setProducts([])
        setLoading(false)
      })
  }, [])

  return (
    <div className="flex flex-col gap-14">
      <section className="bg-surface rounded-lg px-8 py-12 md:py-16 grid gap-8 md:grid-cols-2 items-center">
        <div>
          <p className="text-sm font-medium text-accent">Telefoni, laptopovi, TV i oprema</p>
          <h1 className="text-3xl md:text-4xl font-bold mt-2 max-w-xl leading-tight">
            Tehnika po dobrim cenama, sa dostavom na kućnu adresu
          </h1>
          <p className="text-muted mt-4 max-w-lg">
            Poručite bez registracije, a platite karticom ili pouzećem kada vam kurir donese paket.
          </p>
          <Link
            to="/katalog"
            className="inline-block mt-6 bg-accent hover:bg-accent-dark text-white font-medium px-5 py-2.5 rounded"
          >
            Pogledaj ponudu
          </Link>
        </div>
        <img src="/hero.svg" alt="Laptop, telefon i slušalice" className="w-full max-w-md mx-auto" />
      </section>

      <section>
        <h2 className="text-xl font-bold mb-4">Kategorije</h2>
        <div className="grid gap-3 grid-cols-2 sm:grid-cols-3 lg:grid-cols-5">
          {categories.map((c) => (
            <Link
              key={c.id}
              to={'/katalog?categoryId=' + c.id}
              className="border border-line rounded-lg px-4 py-5 font-medium hover:border-ink"
            >
              {c.name}
            </Link>
          ))}
        </div>
      </section>

      <section>
        <div className="flex items-end justify-between mb-4">
          <h2 className="text-xl font-bold">Iz ponude</h2>
          <Link to="/katalog" className="text-sm text-muted underline hover:text-ink">
            Svi proizvodi
          </Link>
        </div>

        {loading && <p className="text-muted">Učitavanje...</p>}

        {!loading && (
          <div className="grid gap-4 grid-cols-2 lg:grid-cols-4">
            {products.map((p) => (
              <ProductCard key={p.id} product={p} />
            ))}
          </div>
        )}
      </section>

      <section className="grid gap-6 sm:grid-cols-3 border-t border-line pt-8 text-sm">
        <div>
          <p className="font-semibold">Dostava 2-4 radna dana</p>
          <p className="text-muted mt-1">Cena dostave je 490 RSD za celu porudžbinu.</p>
        </div>
        <div>
          <p className="font-semibold">Plaćanje pouzećem</p>
          <p className="text-muted mt-1">Ili karticom odmah pri poručivanju.</p>
        </div>
        <div>
          <p className="font-semibold">Povraćaj u roku od 14 dana</p>
          <p className="text-muted mt-1">Zahtev za povraćaj šaljete iz svojih porudžbina.</p>
        </div>
      </section>
    </div>
  )
}

export default HomePage
