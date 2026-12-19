import { useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import { getModeratorOrders } from '../api/moderator'
import type { ModeratorOrderItem } from '../api/types'
import ModeratorMenu from '../components/layout/ModeratorMenu'
import Dropdown from '../components/ui/Dropdown'
import Pagination from '../components/ui/Pagination'
import StatusBadge from '../components/ui/StatusBadge'
import { formatDate, formatPaymentMethod, formatPrice } from '../utils/format'

function ModeratorPage() {
  const [orders, setOrders] = useState<ModeratorOrderItem[]>([])
  const [status, setStatus] = useState('PROCESSING')
  const [page, setPage] = useState(0)
  const [totalPages, setTotalPages] = useState(0)
  const [totalItems, setTotalItems] = useState(0)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')

  useEffect(() => {
    getModeratorOrders(status, page)
      .then((data) => {
        setOrders(data.items)
        setTotalPages(data.totalPages)
        setTotalItems(data.totalItems)
        setError('')
        setLoading(false)
      })
      .catch(() => {
        setError('Porudžbine trenutno ne mogu da se učitaju.')
        setLoading(false)
      })
  }, [status, page])

  function handleStatusChange(value: string) {
    if (value === status) {
      return
    }
    setLoading(true)
    setPage(0)
    setStatus(value)
  }

  function goToPage(newPage: number) {
    setLoading(true)
    setPage(newPage)
  }

  return (
    <div>
      <ModeratorMenu />
      <div className="flex flex-wrap items-center justify-between gap-3 mb-5">
        <div>
          <h1 className="text-2xl font-bold">Porudžbine</h1>
          {!loading && <p className="text-sm text-muted">{totalItems} porudžbina</p>}
        </div>
        <Dropdown
          label="Status:"
          value={status}
          onChange={handleStatusChange}
          options={[
            { value: '', label: 'Sve porudžbine' },
            { value: 'CREATED', label: 'Čeka plaćanje' },
            { value: 'PROCESSING', label: 'U obradi' },
            { value: 'SHIPPED', label: 'Poslate' },
            { value: 'DELIVERED', label: 'Isporučene' },
            { value: 'CANCELLED', label: 'Otkazane' },
            { value: 'RETURNED', label: 'Vraćene' },
          ]}
        />
      </div>

      {loading && <p className="text-muted">Učitavanje...</p>}

      {!loading && error && <p className="text-red-600">{error}</p>}

      {!loading && !error && orders.length === 0 && (
        <p className="text-muted">Nema porudžbina sa izabranim statusom.</p>
      )}

      {!loading && orders.length > 0 && (
        <div className="border border-line rounded-lg overflow-x-auto">
          <table className="w-full min-w-[600px] text-sm">
            <thead className="bg-surface text-left text-muted">
              <tr>
                <th className="px-4 py-3 font-medium">Broj</th>
                <th className="px-4 py-3 font-medium">Datum</th>
                <th className="px-4 py-3 font-medium">Primalac</th>
                <th className="px-4 py-3 font-medium">Plaćanje</th>
                <th className="px-4 py-3 font-medium">Status</th>
                <th className="px-4 py-3 font-medium text-right">Ukupno</th>
                <th className="px-4 py-3"></th>
              </tr>
            </thead>
            <tbody>
              {orders.map((order) => (
                <tr key={order.id} className="border-t border-line hover:bg-surface">
                  <td className="px-4 py-3 font-medium">{order.number}</td>
                  <td className="px-4 py-3 text-muted">{formatDate(order.createdAt)}</td>
                  <td className="px-4 py-3">{order.recipientName}</td>
                  <td className="px-4 py-3">
                    {formatPaymentMethod(order.paymentMethod)}
                    {order.paymentMethod && (
                      <span className={order.paid ? 'block text-xs text-green-700' : 'block text-xs text-muted'}>
                        {order.paid ? 'plaćeno' : 'nije naplaćeno'}
                      </span>
                    )}
                  </td>
                  <td className="px-4 py-3">
                    <StatusBadge status={order.status} />
                  </td>
                  <td className="px-4 py-3 text-right whitespace-nowrap">{formatPrice(order.total)}</td>
                  <td className="px-4 py-3 text-right">
                    <Link to={'/moderator/porudzbina/' + order.id} className="text-accent hover:underline">
                      Otvori
                    </Link>
                  </td>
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

export default ModeratorPage
