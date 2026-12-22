import { useEffect, useState } from 'react'
import { Link, useParams } from 'react-router-dom'
import { ApiError } from '../api/client'
import { cancelOrder, getModeratorOrder, markCashPaid, markDelivered, shipOrder } from '../api/moderator'
import type { ModeratorOrder } from '../api/types'
import ConfirmDialog from '../components/ui/ConfirmDialog'
import type { ConfirmRequest } from '../components/ui/ConfirmDialog'
import Dropdown from '../components/ui/Dropdown'
import FormField from '../components/ui/FormField'
import StatusBadge from '../components/ui/StatusBadge'
import { useAuth } from '../hooks/useAuth'
import { formatDate, formatPaymentMethod, formatPrice, formatStatus } from '../utils/format'

const couriers = ['D Express', 'Post Express', 'BEX', 'AKS', 'City Express']

function ModeratorOrderPage() {
  const { id } = useParams()
  const { user } = useAuth()
  const [data, setData] = useState<ModeratorOrder | null>(null)
  const [error, setError] = useState('')
  const [courier, setCourier] = useState('')
  const [trackingNumber, setTrackingNumber] = useState('')
  const [reason, setReason] = useState('')
  const [fieldErrors, setFieldErrors] = useState<Record<string, string>>({})
  const [actionError, setActionError] = useState('')
  const [sending, setSending] = useState(false)
  const [confirm, setConfirm] = useState<ConfirmRequest | null>(null)

  useEffect(() => {
    getModeratorOrder(Number(id))
      .then((result) => setData(result))
      .catch(() => setError('Porudžbina nije pronađena.'))
  }, [id])

  function showError(err: unknown) {
    if (err instanceof ApiError) {
      setActionError(err.message)
      setFieldErrors(err.fields)
    } else {
      setActionError('Došlo je do greške. Pokušajte ponovo.')
    }
  }

  async function handleShip(e: React.FormEvent) {
    e.preventDefault()
    setActionError('')

    const errors: Record<string, string> = {}
    if (courier === '') {
      errors.courier = 'Izaberite kurirsku službu.'
    }
    if (trackingNumber.trim() === '') {
      errors.trackingNumber = 'Unesite broj za praćenje.'
    }
    setFieldErrors(errors)
    if (Object.keys(errors).length > 0) {
      return
    }

    setSending(true)
    try {
      const result = await shipOrder(Number(id), courier, trackingNumber.trim())
      setData(result)
    } catch (err) {
      showError(err)
    }
    setSending(false)
  }

  function askDelivered() {
    setConfirm({
      title: 'Isporuka',
      message: 'Da li je kurir predao porudžbinu kupcu?',
      confirmText: 'Označi kao isporučenu',
      action: handleDelivered,
    })
  }

  function askCashPaid() {
    setConfirm({
      title: 'Naplata pouzećem',
      message: 'Da li je kurir naplatio iznos od kupca? Porudžbina će biti označena kao plaćena.',
      confirmText: 'Upiši naplatu',
      action: handleCashPaid,
    })
  }

  function askCancel() {
    setActionError('')
    if (reason.trim() === '') {
      setFieldErrors({ reason: 'Unesite razlog otkazivanja.' })
      return
    }
    setFieldErrors({})
    setConfirm({
      title: 'Otkazivanje porudžbine',
      message: 'Porudžbina će biti otkazana, a kupcu će biti poslat email sa razlogom. Ako je plaćeno karticom, novac se vraća kupcu.',
      confirmText: 'Otkaži porudžbinu',
      danger: true,
      action: handleCancel,
    })
  }

  async function handleCancel() {
    setActionError('')
    setSending(true)
    try {
      const result = await cancelOrder(Number(id), reason.trim())
      setData(result)
      setReason('')
    } catch (err) {
      showError(err)
    }
    setSending(false)
  }

  async function handleDelivered() {
    setActionError('')
    setSending(true)
    try {
      const result = await markDelivered(Number(id))
      setData(result)
    } catch (err) {
      showError(err)
    }
    setSending(false)
  }

  async function handleCashPaid() {
    setActionError('')
    setSending(true)
    try {
      const result = await markCashPaid(Number(id))
      setData(result)
    } catch (err) {
      showError(err)
    }
    setSending(false)
  }

  if (error) {
    return (
      <div className="text-center py-16">
        <h1 className="text-2xl font-bold">{error}</h1>
        <Link to="/moderator" className="inline-block mt-6 underline">
          Nazad na porudžbine
        </Link>
      </div>
    )
  }

  if (!data) {
    return <p className="text-muted">Učitavanje...</p>
  }

  const order = data.order
  const canEdit = user !== null && user.role === 'MODERATOR'
  const canShip = order.status === 'PROCESSING'
  const canDeliver = order.status === 'SHIPPED'
  const canCash =
    data.paymentMethod === 'CASH_ON_DELIVERY' &&
    !data.paid &&
    (order.status === 'SHIPPED' || order.status === 'DELIVERED')

  const courierOptions = []
  for (const c of couriers) {
    courierOptions.push({ value: c, label: c })
  }

  return (
    <div>
      <Link to="/moderator" className="text-sm text-muted hover:text-ink">
        ← Nazad na porudžbine
      </Link>

      <div className="flex flex-wrap items-center gap-3 mt-3">
        <h1 className="text-2xl font-bold">Porudžbina {order.number}</h1>
        <StatusBadge status={order.status} />
      </div>
      <p className="text-muted text-sm mt-1">Napravljena {formatDate(order.createdAt)}</p>

      <div className="grid gap-8 lg:grid-cols-[1fr_340px] mt-6">
        <div>
          <div className="border border-line rounded-lg overflow-x-auto">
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
        </div>

        <aside className="flex flex-col gap-4 text-sm">
          <div className="border border-line rounded-lg p-4">
            <h2 className="font-semibold mb-3">Akcije</h2>

            {!canEdit && <p className="text-muted">Samo moderator može da menja porudžbinu.</p>}

            {canEdit && canShip && (
              <form onSubmit={handleShip} className="flex flex-col gap-3">
                <div className="flex flex-col gap-1">
                  <span className="text-sm font-medium">Kurirska služba</span>
                  <Dropdown
                    full
                    placeholder="Izaberite kurirsku službu"
                    value={courier}
                    onChange={(value) => setCourier(value)}
                    options={courierOptions}
                    error={fieldErrors.courier !== undefined}
                  />
                  {fieldErrors.courier && <p className="text-sm text-red-600">{fieldErrors.courier}</p>}
                </div>
                <FormField
                  id="trackingNumber"
                  maxLength={100}
                  label="Broj za praćenje"
                  value={trackingNumber}
                  onChange={(e) => setTrackingNumber(e.target.value)}
                  error={fieldErrors.trackingNumber}
                />
                <button
                  type="submit"
                  disabled={sending}
                  className="bg-accent hover:bg-accent-dark text-white py-2 rounded disabled:opacity-60"
                >
                  {sending ? 'Slanje...' : 'Pošalji porudžbinu'}
                </button>
              </form>
            )}

            {canEdit && canShip && (
              <div className="flex flex-col gap-2 mt-6 pt-4 border-t border-line">
                <label htmlFor="reason" className="text-sm font-medium">
                  Razlog otkazivanja
                </label>
                <textarea
                  id="reason"
                  rows={3}
                  maxLength={300}
                  value={reason}
                  onChange={(e) => setReason(e.target.value)}
                  placeholder="Na primer: Kupac se ne javlja"
                  className={
                    'border rounded px-3 py-2 outline-none focus:border-ink ' +
                    (fieldErrors.reason ? 'border-red-500' : 'border-line')
                  }
                />
                <div className="flex justify-between text-xs text-muted">
                  <span>Kupac će videti ovaj razlog u emailu.</span>
                  <span>{reason.length}/300</span>
                </div>
                {fieldErrors.reason && <p className="text-sm text-red-600">{fieldErrors.reason}</p>}
                <button
                  type="button"
                  onClick={askCancel}
                  disabled={sending}
                  className="border border-red-600 text-red-600 hover:bg-red-50 rounded py-2 disabled:opacity-60"
                >
                  Otkaži porudžbinu
                </button>
              </div>
            )}

            {canEdit && canDeliver && (
              <button
                onClick={askDelivered}
                disabled={sending}
                className="w-full bg-accent hover:bg-accent-dark text-white py-2 rounded disabled:opacity-60"
              >
                Označi kao isporučenu
              </button>
            )}

            {canEdit && canCash && (
              <button
                onClick={askCashPaid}
                disabled={sending}
                className="w-full mt-2 border border-ink rounded py-2 hover:bg-ink hover:text-white disabled:opacity-60"
              >
                Upiši naplatu pouzećem
              </button>
            )}

            {canEdit && !canShip && !canDeliver && !canCash && (
              <p className="text-muted">Za ovaj status nema akcija.</p>
            )}

            {actionError && <p className="text-red-600 mt-3">{actionError}</p>}
          </div>

          <div className="border border-line rounded-lg p-4">
            <h2 className="font-semibold mb-2">Dostava</h2>
            <p>{order.recipientName}</p>
            <p>{order.address}</p>
            <p>{order.phone}</p>
            <p className="text-muted">{order.email}</p>
          </div>

          <div className="border border-line rounded-lg p-4">
            <h2 className="font-semibold mb-2">Plaćanje</h2>
            <div className="flex justify-between">
              <span className="text-muted">Način</span>
              <span>{formatPaymentMethod(data.paymentMethod)}</span>
            </div>
            <div className="flex justify-between mt-1">
              <span className="text-muted">Plaćeno</span>
              <span className={data.paid ? 'text-green-700' : ''}>{data.paid ? 'Da' : 'Ne'}</span>
            </div>
            {data.refunded > 0 && (
              <div className="flex justify-between mt-1">
                <span className="text-muted">Vraćeno kupcu</span>
                <span>{formatPrice(data.refunded)}</span>
              </div>
            )}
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
        </aside>
      </div>

      {confirm && <ConfirmDialog request={confirm} onClose={() => setConfirm(null)} />}
    </div>
  )
}

export default ModeratorOrderPage
