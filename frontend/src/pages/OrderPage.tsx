import { useEffect, useState } from 'react'
import { Link, useParams } from 'react-router-dom'
import { ApiError } from '../api/client'
import { cancelOrder, getOrder } from '../api/orders'
import type { Order } from '../api/types'
import PaymentForm from '../components/order/PaymentForm'
import ReturnSection from '../components/order/ReturnSection'
import ConfirmDialog from '../components/ui/ConfirmDialog'
import type { ConfirmRequest } from '../components/ui/ConfirmDialog'
import StatusBadge from '../components/ui/StatusBadge'
import { formatDate, formatPrice, formatStatus } from '../utils/format'

function OrderPage() {
  const { id } = useParams()
  const [order, setOrder] = useState<Order | null>(null)
  const [error, setError] = useState('')
  const [cancelError, setCancelError] = useState('')
  const [cancelling, setCancelling] = useState(false)
  const [confirm, setConfirm] = useState<ConfirmRequest | null>(null)

  useEffect(() => {
    getOrder(Number(id))
      .then((data) => setOrder(data))
      .catch(() => setError('Porudžbina nije pronađena.'))
  }, [id])

  function askCancel() {
    setConfirm({
      title: 'Otkazivanje porudžbine',
      message: 'Da li sigurno želite da otkažete porudžbinu? Rezervisani proizvodi biće vraćeni u ponudu.',
      confirmText: 'Otkaži porudžbinu',
      danger: true,
      action: handleCancel,
    })
  }

  async function handleCancel() {
    if (!order) {
      return
    }
    setCancelError('')
    setCancelling(true)
    try {
      const data = await cancelOrder(order.id)
      setOrder(data)
    } catch (err) {
      if (err instanceof ApiError) {
        setCancelError(err.message)
      } else {
        setCancelError('Porudžbina nije otkazana.')
      }
    }
    setCancelling(false)
  }

  if (error) {
    return (
      <div className="text-center py-16">
        <h1 className="text-2xl font-bold">{error}</h1>
        <Link to="/" className="inline-block mt-6 underline">
          Na početnu
        </Link>
      </div>
    )
  }

  if (!order) {
    return <p className="text-muted">Učitavanje...</p>
  }

  return (
    <div className="max-w-3xl">
      <div className="flex flex-wrap items-center gap-3">
        <h1 className="text-2xl font-bold">Porudžbina {order.number}</h1>
        <StatusBadge status={order.status} />
      </div>
      <p className="text-muted text-sm mt-1">Napravljena {formatDate(order.createdAt)}</p>

      {order.status === 'CREATED' && order.reservationExpiresAt && (
        <p className="text-sm text-muted mt-4">
          Proizvodi su rezervisani do {formatDate(order.reservationExpiresAt)}. Ako porudžbina ne bude plaćena do
          tada, biće automatski otkazana.
        </p>
      )}

      {order.status === 'CREATED' && (
        <button
          onClick={askCancel}
          disabled={cancelling}
          className="mt-3 border border-red-600 text-red-600 rounded px-4 py-1.5 text-sm hover:bg-red-50 disabled:opacity-60"
        >
          {cancelling ? 'Otkazivanje...' : 'Otkaži porudžbinu'}
        </button>
      )}
      {cancelError && <p className="text-sm text-red-600 mt-2">{cancelError}</p>}

      {order.status === 'CREATED' && <PaymentForm orderId={order.id} onPaid={(data) => setOrder(data)} />}

      <ReturnSection order={order} onChange={(data) => setOrder(data)} />

      <div className="grid gap-4 sm:grid-cols-2 mt-6 text-sm">
        <div className="border border-line rounded-lg p-4">
          <h2 className="font-semibold mb-2">Dostava</h2>
          <p>{order.recipientName}</p>
          <p>{order.address}</p>
          <p>{order.phone}</p>
          <p className="text-muted">{order.email}</p>
        </div>

        {order.shipment && (
          <div className="border border-line rounded-lg p-4">
            <h2 className="font-semibold mb-2">Pošiljka</h2>
            <p>{order.shipment.courier}</p>
            <p className="text-muted">Broj za praćenje: {order.shipment.trackingNumber}</p>
            {order.shipment.shippedAt && <p className="text-muted">Poslato {formatDate(order.shipment.shippedAt)}</p>}
            {order.shipment.deliveredAt && (
              <p className="text-muted">Isporučeno {formatDate(order.shipment.deliveredAt)}</p>
            )}
          </div>
        )}
      </div>

      <div className="border border-line rounded-lg overflow-x-auto mt-6">
        <table className="w-full min-w-[600px] text-sm">
          <thead className="bg-surface text-left text-muted">
            <tr>
              <th className="px-4 py-3 font-medium">Proizvod</th>
              <th className="px-4 py-3 font-medium">Cena</th>
              <th className="px-4 py-3 font-medium">Količina</th>
              <th className="px-4 py-3 font-medium text-right">Iznos</th>
            </tr>
          </thead>
          <tbody>
            {order.items.map((item, index) => (
              <tr key={index} className="border-t border-line">
                <td className="px-4 py-3">{item.name}</td>
                <td className="px-4 py-3">{formatPrice(item.price)}</td>
                <td className="px-4 py-3">{item.quantity}</td>
                <td className="px-4 py-3 text-right">{formatPrice(item.amount)}</td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>

      <div className="mt-4 ml-auto max-w-xs text-sm flex flex-col gap-1">
        <div className="flex justify-between">
          <span className="text-muted">Proizvodi</span>
          <span>{formatPrice(order.subtotal)}</span>
        </div>
        <div className="flex justify-between">
          <span className="text-muted">Dostava</span>
          <span>{formatPrice(order.shippingFee)}</span>
        </div>
        <div className="flex justify-between font-bold text-base">
          <span>Ukupno</span>
          <span>{formatPrice(order.total)}</span>
        </div>
      </div>

      <h2 className="font-semibold mt-8 mb-3">Istorija statusa</h2>
      <ul className="text-sm border-l-2 border-line ml-1">
        {order.history.map((change, index) => (
          <li key={index} className="pl-4 pb-3 relative">
            <span className="absolute -left-[5px] top-1.5 w-2 h-2 rounded-full bg-accent"></span>
            <span className="font-medium">{formatStatus(change.toStatus)}</span>
            <span className="text-muted ml-2">{formatDate(change.changedAt)}</span>
          </li>
        ))}
      </ul>

      {confirm && <ConfirmDialog request={confirm} onClose={() => setConfirm(null)} />}
    </div>
  )
}

export default OrderPage
