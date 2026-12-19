import { useEffect, useState } from 'react'
import { getCustomersReport, getProductsReport, getSalesReport } from '../api/admin'
import { ApiError } from '../api/client'
import type { CustomerRow, ProductSalesRow, SalesRow } from '../api/types'
import AdminMenu from '../components/layout/AdminMenu'
import { formatMonth, formatPrice } from '../utils/format'

function AdminReportsPage() {
  const [sales, setSales] = useState<SalesRow[]>([])
  const [products, setProducts] = useState<ProductSalesRow[]>([])
  const [customers, setCustomers] = useState<CustomerRow[]>([])
  const [fromInput, setFromInput] = useState('')
  const [toInput, setToInput] = useState('')
  const [from, setFrom] = useState('')
  const [to, setTo] = useState('')
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')

  useEffect(() => {
    Promise.all([getSalesReport(from, to), getProductsReport(from, to), getCustomersReport(from, to)])
      .then((results) => {
        setSales(results[0])
        setProducts(results[1])
        setCustomers(results[2])
        setError('')
        setLoading(false)
      })
      .catch((err) => {
        if (err instanceof ApiError && err.fields.from) {
          setError(err.fields.from)
        } else {
          setError('Izveštaji trenutno ne mogu da se učitaju.')
        }
        setLoading(false)
      })
  }, [from, to])

  function applyPeriod() {
    if (fromInput && toInput && fromInput > toInput) {
      setError('Početni datum je posle krajnjeg.')
      return
    }
    if (fromInput === from && toInput === to) {
      return
    }
    setLoading(true)
    setFrom(fromInput)
    setTo(toInput)
  }

  function resetPeriod() {
    setFromInput('')
    setToInput('')
    if (from === '' && to === '') {
      return
    }
    setLoading(true)
    setFrom('')
    setTo('')
  }

  let totalPaid = 0
  let totalRefunded = 0
  let totalNet = 0
  let totalOrders = 0
  let maxPaid = 0
  for (const row of sales) {
    totalPaid += row.paid
    totalRefunded += row.refunded
    totalNet += row.net
    totalOrders += row.orders
    if (row.paid > maxPaid) {
      maxPaid = row.paid
    }
  }

  function getWidth(amount: number) {
    if (maxPaid === 0) {
      return '0%'
    }
    return (amount / maxPaid) * 100 + '%'
  }

  function getRefundedWidth(row: SalesRow) {
    if (row.paid === 0) {
      return '0%'
    }
    return (row.refunded / row.paid) * 100 + '%'
  }

  return (
    <div>
      <AdminMenu />
      <div className="flex flex-wrap items-end justify-between gap-4 mb-6">
        <div>
          <h1 className="text-2xl font-bold">Izveštaji</h1>
          <p className="text-sm text-muted">
            {from || to ? 'Izabrani period' : 'Poslednjih 12 meseci'}
          </p>
        </div>

        <div className="flex flex-wrap items-end gap-2 text-sm">
          <label className="flex flex-col gap-1">
            <span className="text-muted">Od</span>
            <input
              type="date"
              value={fromInput}
              onChange={(e) => setFromInput(e.target.value)}
              className="border border-line rounded px-2 py-1.5"
            />
          </label>
          <label className="flex flex-col gap-1">
            <span className="text-muted">Do</span>
            <input
              type="date"
              value={toInput}
              onChange={(e) => setToInput(e.target.value)}
              className="border border-line rounded px-2 py-1.5"
            />
          </label>
          <button onClick={applyPeriod} className="border border-ink rounded px-3 py-1.5 hover:bg-ink hover:text-white">
            Primeni
          </button>
          <button onClick={resetPeriod} className="text-muted underline hover:text-ink px-1 py-1.5">
            Poništi
          </button>
        </div>
      </div>

      {loading && <p className="text-muted">Učitavanje...</p>}

      {!loading && error && <p className="text-red-600">{error}</p>}

      {!loading && !error && (
        <>
          <div className="grid gap-4 grid-cols-2 lg:grid-cols-4 mb-8">
            <div className="border border-line rounded-lg p-4">
              <p className="text-sm text-muted">Naplaćeno</p>
              <p className="text-xl font-bold mt-1">{formatPrice(totalPaid)}</p>
            </div>
            <div className="border border-line rounded-lg p-4">
              <p className="text-sm text-muted">Vraćeno kupcima</p>
              <p className="text-xl font-bold mt-1">{formatPrice(totalRefunded)}</p>
            </div>
            <div className="border border-line rounded-lg p-4">
              <p className="text-sm text-muted">Neto prihod</p>
              <p className="text-xl font-bold mt-1 text-accent">{formatPrice(totalNet)}</p>
            </div>
            <div className="border border-line rounded-lg p-4">
              <p className="text-sm text-muted">Porudžbina</p>
              <p className="text-xl font-bold mt-1">{totalOrders}</p>
            </div>
          </div>

          <div className="border border-line rounded-lg p-4 mb-8">
            <div className="flex flex-wrap items-center justify-between gap-3 mb-4">
              <h2 className="font-semibold">Prodaja po mesecima</h2>
              <div className="flex gap-4 text-xs text-muted">
                <span className="flex items-center gap-1.5">
                  <span className="w-3 h-3 rounded-sm bg-accent"></span>
                  Naplaćeno
                </span>
                <span className="flex items-center gap-1.5">
                  <span className="w-3 h-3 rounded-sm bg-gray-400"></span>
                  Vraćeno kupcima
                </span>
              </div>
            </div>
            {sales.length === 0 && <p className="text-sm text-muted">Nema podataka za izabrani period.</p>}
            <ul className="flex flex-col gap-2 text-sm">
              {sales.map((row) => (
                <li key={row.month} className="grid grid-cols-[70px_1fr_110px] sm:grid-cols-[80px_1fr_150px] items-center gap-3">
                  <span className="text-muted">{formatMonth(row.month)}</span>
                  <div className="h-5 bg-surface rounded">
                    <div
                      className="h-5 bg-accent rounded flex justify-end overflow-hidden"
                      style={{ width: getWidth(row.paid) }}
                    >
                      <div className="h-5 bg-gray-400" style={{ width: getRefundedWidth(row) }}></div>
                    </div>
                  </div>
                  <span className="text-right">
                    {formatPrice(row.paid)}
                    {row.refunded > 0 && (
                      <span className="block text-xs text-muted">vraćeno {formatPrice(row.refunded)}</span>
                    )}
                  </span>
                </li>
              ))}
            </ul>
          </div>

          <div className="grid gap-8 lg:grid-cols-2">
            <div>
              <h2 className="font-semibold mb-3">Najprodavaniji proizvodi</h2>
              {products.length === 0 ? (
                <p className="text-sm text-muted">Nema prodatih proizvoda.</p>
              ) : (
                <div className="overflow-x-auto">
                  <table className="w-full min-w-[400px] text-sm border border-line">
                    <thead className="bg-surface text-left">
                      <tr>
                        <th className="p-2">#</th>
                        <th className="p-2">Proizvod</th>
                        <th className="p-2 text-right">Prodato</th>
                        <th className="p-2 text-right">Prihod</th>
                      </tr>
                    </thead>
                    <tbody>
                      {products.map((p, index) => (
                        <tr key={p.productId} className="border-t border-line">
                          <td className="p-2 text-muted">{index + 1}</td>
                          <td className="p-2">{p.name}</td>
                          <td className="p-2 text-right">{p.quantity} kom</td>
                          <td className="p-2 text-right whitespace-nowrap">{formatPrice(p.revenue)}</td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>
              )}
            </div>

            <div>
              <h2 className="font-semibold mb-3">Najbolji kupci</h2>
              {customers.length === 0 ? (
                <p className="text-sm text-muted">Nema kupovina kupaca sa nalogom.</p>
              ) : (
                <div className="overflow-x-auto">
                  <table className="w-full min-w-[400px] text-sm border border-line">
                    <thead className="bg-surface text-left">
                      <tr>
                        <th className="p-2">#</th>
                        <th className="p-2">Kupac</th>
                        <th className="p-2 text-right">Porudžbina</th>
                        <th className="p-2 text-right">Potrošeno</th>
                      </tr>
                    </thead>
                    <tbody>
                      {customers.map((c, index) => (
                        <tr key={c.userId} className="border-t border-line">
                          <td className="p-2 text-muted">{index + 1}</td>
                          <td className="p-2">
                            {c.firstName} {c.lastName}
                            <span className="block text-xs text-muted">{c.email}</span>
                          </td>
                          <td className="p-2 text-right">{c.orders}</td>
                          <td className="p-2 text-right whitespace-nowrap">{formatPrice(c.spent)}</td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>
              )}
            </div>
          </div>
        </>
      )}
    </div>
  )
}

export default AdminReportsPage
