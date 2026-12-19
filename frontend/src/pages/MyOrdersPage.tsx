import { useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import { getMyOrders } from '../api/orders'
import type { OrderSummary } from '../api/types'
import Pagination from '../components/ui/Pagination'
import { formatDate, formatPrice, formatStatus } from '../utils/format'

function MyOrdersPage() {
  const [orders, setOrders] = useState<OrderSummary[]>([])
  const [page, setPage] = useState(0)
  const [totalPages, setTotalPages] = useState(0)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')

  useEffect(() => {
    getMyOrders(page)
      .then((data) => {
        setOrders(data.items)
        setTotalPages(data.totalPages)
        setError('')
        setLoading(false)
      })
      .catch(() => {
        setError('Porudžbine trenutno ne mogu da se učitaju.')
        setLoading(false)
      })
  }, [page])

  function goToPage(newPage: number) {
    setLoading(true)
    setPage(newPage)
  }

  return (
    <div className="max-w-3xl">
      <h1 className="text-2xl font-bold mb-5">Moje porudžbine</h1>

      {loading && <p className="text-muted">Učitavanje...</p>}

      {!loading && error && <p className="text-red-600">{error}</p>}

      {!loading && !error && orders.length === 0 && (
        <p className="text-muted">
          Još nemate porudžbina.{' '}
          <Link to="/katalog" className="underline">
            Pogledajte ponudu
          </Link>
        </p>
      )}

      {!loading && orders.length > 0 && (
        <div className="overflow-x-auto">
          <table className="w-full min-w-[600px] text-sm border border-line">
            <thead className="bg-surface text-left">
              <tr>
                <th className="p-2">Broj</th>
                <th className="p-2">Datum</th>
                <th className="p-2">Status</th>
                <th className="p-2 text-right">Ukupno</th>
              </tr>
            </thead>
            <tbody>
              {orders.map((order) => (
                <tr key={order.id} className="border-t border-line">
                  <td className="p-2">
                    <Link to={'/porudzbina/' + order.id} className="underline">
                      {order.number}
                    </Link>
                  </td>
                  <td className="p-2">{formatDate(order.createdAt)}</td>
                  <td className="p-2">{formatStatus(order.status)}</td>
                  <td className="p-2 text-right">{formatPrice(order.total)}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}

      {!loading && <Pagination page={page} totalPages={totalPages} onChange={goToPage} />}
    </div>
  )
}

export default MyOrdersPage
