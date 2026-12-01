import { useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import { getAdminProducts, setProductActive } from '../api/admin'
import { getCategories } from '../api/catalog'
import type { AdminProductListItem, Category } from '../api/types'
import { formatPrice } from '../utils/format'
import AdminMenu from '../components/layout/AdminMenu'

function AdminPage() {
  const [products, setProducts] = useState<AdminProductListItem[]>([])
  const [categories, setCategories] = useState<Category[]>([])
  const [searchInput, setSearchInput] = useState('')
  const [search, setSearch] = useState('')
  const [active, setActive] = useState('')
  const [page, setPage] = useState(0)
  const [totalPages, setTotalPages] = useState(0)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')

  useEffect(() => {
    getCategories()
      .then((data) => setCategories(data))
      .catch(() => setCategories([]))
  }, [])

  useEffect(() => {
    getAdminProducts(search, active, page)
      .then((data) => {
        setProducts(data.items)
        setTotalPages(data.totalPages)
        setError('')
        setLoading(false)
      })
      .catch(() => {
        setError('Proizvodi trenutno ne mogu da se učitaju.')
        setLoading(false)
      })
  }, [search, active, page])

  function getCategoryName(id: number) {
    for (const c of categories) {
      if (c.id === id) {
        return c.name
      }
      for (const child of c.children) {
        if (child.id === id) {
          return child.name
        }
      }
    }
    return ''
  }

  function handleSearch() {
    setLoading(true)
    setPage(0)
    setSearch(searchInput.trim())
  }

  function handleActiveChange(value: string) {
    setLoading(true)
    setPage(0)
    setActive(value)
  }

  function goToPage(newPage: number) {
    setLoading(true)
    setPage(newPage)
  }

  async function toggleActive(product: AdminProductListItem) {
    try {
      const data = await setProductActive(product.id, !product.active)
      const newList = []
      for (const p of products) {
        if (p.id === product.id) {
          newList.push({ ...p, active: data.active })
        } else {
          newList.push(p)
        }
      }
      setProducts(newList)
    } catch {
      setError('Promena nije uspela. Pokušajte ponovo.')
    }
  }

  return (
    <div>
      <AdminMenu />
      <div className="flex flex-wrap items-center justify-between gap-3 mb-5">
        <h1 className="text-2xl font-bold">Proizvodi</h1>
        <Link to="/admin/proizvod/novi" className="bg-accent hover:bg-accent-dark text-white px-4 py-2 rounded text-sm">
          Dodaj proizvod
        </Link>
      </div>

      <div className="flex flex-wrap items-center gap-3 mb-5 text-sm">
        <input
          type="search"
          placeholder="Pretraga po nazivu"
          value={searchInput}
          onChange={(e) => setSearchInput(e.target.value)}
          onKeyDown={(e) => {
            if (e.key === 'Enter') {
              handleSearch()
            }
          }}
          className="border border-line rounded px-3 py-1.5 w-56"
        />
        <button onClick={handleSearch} className="border border-ink rounded px-3 py-1.5 hover:bg-ink hover:text-white">
          Traži
        </button>
        <select
          value={active}
          onChange={(e) => handleActiveChange(e.target.value)}
          className="border border-line rounded px-2 py-1.5"
        >
          <option value="">Svi proizvodi</option>
          <option value="true">Samo aktivni</option>
          <option value="false">Samo neaktivni</option>
        </select>
      </div>

      {loading && <p className="text-muted">Učitavanje...</p>}

      {!loading && error && <p className="text-red-600 mb-4">{error}</p>}

      {!loading && products.length === 0 && !error && <p className="text-muted">Nema proizvoda.</p>}

      {!loading && products.length > 0 && (
        <table className="w-full text-sm border border-line">
          <thead className="bg-surface text-left">
            <tr>
              <th className="p-2">ID</th>
              <th className="p-2">Naziv</th>
              <th className="p-2">Kategorija</th>
              <th className="p-2">Cena</th>
              <th className="p-2">Na stanju</th>
              <th className="p-2">Rezervisano</th>
              <th className="p-2">Status</th>
              <th className="p-2"></th>
            </tr>
          </thead>
          <tbody>
            {products.map((p) => (
              <tr key={p.id} className="border-t border-line">
                <td className="p-2">{p.id}</td>
                <td className="p-2">{p.name}</td>
                <td className="p-2">{getCategoryName(p.categoryId)}</td>
                <td className="p-2">{formatPrice(p.price)}</td>
                <td className="p-2">{p.quantity}</td>
                <td className="p-2">{p.reserved}</td>
                <td className="p-2">
                  {p.active ? (
                    <span className="text-green-700">Aktivan</span>
                  ) : (
                    <span className="text-red-600">Neaktivan</span>
                  )}
                </td>
                <td className="p-2 text-right whitespace-nowrap">
                  <Link to={'/admin/proizvod/' + p.id} className="underline mr-3">
                    Izmeni
                  </Link>
                  <button onClick={() => toggleActive(p)} className="text-muted underline hover:text-ink">
                    {p.active ? 'Deaktiviraj' : 'Aktiviraj'}
                  </button>
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      )}

      {!loading && totalPages > 1 && (
        <div className="flex items-center justify-center gap-4 mt-6 text-sm">
          <button
            onClick={() => goToPage(page - 1)}
            disabled={page === 0}
            className="border border-line rounded px-3 py-1.5 disabled:opacity-50"
          >
            Prethodna
          </button>
          <span>
            Strana {page + 1} od {totalPages}
          </span>
          <button
            onClick={() => goToPage(page + 1)}
            disabled={page + 1 >= totalPages}
            className="border border-line rounded px-3 py-1.5 disabled:opacity-50"
          >
            Sledeća
          </button>
        </div>
      )}
    </div>
  )
}

export default AdminPage
