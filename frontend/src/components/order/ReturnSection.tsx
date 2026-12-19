import { useState } from 'react'
import { ApiError } from '../../api/client'
import { requestReturn } from '../../api/orders'
import type { Order } from '../../api/types'
import ReturnBadge from '../ui/ReturnBadge'
import { formatDate } from '../../utils/format'

const RETURN_DAYS = 14

interface ReturnSectionProps {
  order: Order
  onChange: (order: Order) => void
}

function ReturnSection({ order, onChange }: ReturnSectionProps) {
  const [open, setOpen] = useState(false)
  const [reason, setReason] = useState('')
  const [error, setError] = useState('')
  const [sending, setSending] = useState(false)

  async function handleSubmit(e: React.FormEvent) {
    e.preventDefault()
    setError('')
    if (reason.trim().length < 5) {
      setError('Razlog mora imati bar 5 znakova.')
      return
    }

    setSending(true)
    try {
      const data = await requestReturn(order.id, reason.trim())
      onChange(data)
    } catch (err) {
      if (err instanceof ApiError) {
        if (err.fields.reason) {
          setError(err.fields.reason)
        } else {
          setError(err.message)
        }
      } else {
        setError('Zahtev nije poslat. Pokušajte ponovo.')
      }
    }
    setSending(false)
  }

  if (order.returnRequest) {
    return (
      <div className="border border-line rounded p-4 mt-6 text-sm">
        <div className="flex items-center gap-3 mb-2">
          <h2 className="font-semibold">Zahtev za povraćaj</h2>
          <ReturnBadge status={order.returnRequest.status} />
        </div>
        <p>{order.returnRequest.reason}</p>
        <p className="text-muted mt-2">Poslat {formatDate(order.returnRequest.requestedAt)}</p>
        {order.returnRequest.processedAt && (
          <p className="text-muted">Obrađen {formatDate(order.returnRequest.processedAt)}</p>
        )}
        {order.returnRequest.receivedAt && (
          <p className="text-muted">Roba primljena {formatDate(order.returnRequest.receivedAt)}</p>
        )}
        {order.returnRequest.status === 'REQUESTED' && (
          <p className="text-muted mt-2">Moderator će uskoro pregledati vaš zahtev.</p>
        )}
        {order.returnRequest.status === 'APPROVED' && (
          <p className="text-blue-800 mt-2">
            Povraćaj je odobren. Pošaljite proizvod nazad kurirskom službom. Novac vraćamo kada roba stigne do nas.
          </p>
        )}
        {order.returnRequest.status === 'RECEIVED' && (
          <p className="text-green-700 mt-2">Roba je stigla. Novac je vraćen na isti način na koji je plaćen.</p>
        )}
      </div>
    )
  }

  if (order.status !== 'DELIVERED' || !order.shipment || !order.shipment.deliveredAt) {
    return null
  }

  const deadline = new Date(order.shipment.deliveredAt)
  deadline.setDate(deadline.getDate() + RETURN_DAYS)

  if (deadline < new Date()) {
    return <p className="text-sm text-muted mt-6">Rok od {RETURN_DAYS} dana za povraćaj je istekao.</p>
  }

  return (
    <div className="border border-line rounded p-4 mt-6 text-sm">
      <h2 className="font-semibold mb-1">Povraćaj</h2>
      <p className="text-muted">Povraćaj možete zatražiti do {formatDate(deadline.toISOString())}.</p>

      {!open && (
        <button
          onClick={() => setOpen(true)}
          className="mt-3 border border-ink rounded px-4 py-1.5 hover:bg-ink hover:text-white"
        >
          Zatraži povraćaj
        </button>
      )}

      {open && (
        <form onSubmit={handleSubmit} className="mt-3 flex flex-col gap-2">
          <label htmlFor="reason" className="font-medium">
            Razlog povraćaja
          </label>
          <textarea
            id="reason"
            rows={3}
            value={reason}
            onChange={(e) => setReason(e.target.value)}
            maxLength={1000}
            className="border border-line rounded px-3 py-2 outline-none focus:border-ink"
          />
          {error && <p className="text-red-600">{error}</p>}
          <div className="flex gap-2">
            <button
              type="submit"
              disabled={sending}
              className="bg-accent hover:bg-accent-dark text-white rounded px-4 py-1.5 disabled:opacity-60"
            >
              {sending ? 'Slanje...' : 'Pošalji zahtev'}
            </button>
            <button
              type="button"
              onClick={() => setOpen(false)}
              className="border border-line rounded px-4 py-1.5 hover:border-ink"
            >
              Odustani
            </button>
          </div>
        </form>
      )}
    </div>
  )
}

export default ReturnSection
