import { useState } from 'react'
import { ApiError } from '../../api/client'
import { payOrder } from '../../api/orders'
import type { Order, PaymentData } from '../../api/types'
import FormField from '../ui/FormField'

interface PaymentFormProps {
  orderId: number
  onPaid: (order: Order) => void
}

function PaymentForm({ orderId, onPaid }: PaymentFormProps) {
  const [method, setMethod] = useState('CARD')
  const [number, setNumber] = useState('')
  const [holderName, setHolderName] = useState('')
  const [expiryMonth, setExpiryMonth] = useState('')
  const [expiryYear, setExpiryYear] = useState('')
  const [cvc, setCvc] = useState('')
  const [fieldErrors, setFieldErrors] = useState<Record<string, string>>({})
  const [error, setError] = useState('')
  const [sending, setSending] = useState(false)

  function checkCard() {
    const errors: Record<string, string> = {}
    if (!/^[0-9 ]{12,23}$/.test(number.trim())) {
      errors.number = 'Unesite ispravan broj kartice.'
    }
    if (holderName.trim() === '') {
      errors.holderName = 'Unesite ime na kartici.'
    }
    const month = Number(expiryMonth)
    if (!Number.isInteger(month) || month < 1 || month > 12) {
      errors.expiryMonth = 'Mesec mora biti od 1 do 12.'
    }
    const year = Number(expiryYear)
    if (!Number.isInteger(year) || year < new Date().getFullYear()) {
      errors.expiryYear = 'Unesite ispravnu godinu.'
    }
    if (!/^[0-9]{3,4}$/.test(cvc.trim())) {
      errors.cvc = 'CVC ima 3 ili 4 cifre.'
    }
    return errors
  }

  async function handleSubmit(e: React.FormEvent) {
    e.preventDefault()
    setError('')

    let data: PaymentData = { method: 'CASH_ON_DELIVERY' }
    if (method === 'CARD') {
      const errors = checkCard()
      setFieldErrors(errors)
      if (Object.keys(errors).length > 0) {
        return
      }
      data = {
        method: 'CARD',
        card: {
          number: number.trim(),
          holderName: holderName.trim(),
          expiryMonth: Number(expiryMonth),
          expiryYear: Number(expiryYear),
          cvc: cvc.trim(),
        },
      }
    }

    setSending(true)
    try {
      const order = await payOrder(orderId, data)
      onPaid(order)
    } catch (err) {
      if (err instanceof ApiError) {
        setError(err.message)
        const errors: Record<string, string> = {}
        for (const key of Object.keys(err.fields)) {
          errors[key.replace('card.', '')] = err.fields[key]
        }
        setFieldErrors(errors)
      } else {
        setError('Plaćanje nije uspelo. Pokušajte ponovo.')
      }
    }
    setSending(false)
  }

  let buttonText = 'Plati karticom'
  if (method === 'CASH_ON_DELIVERY') {
    buttonText = 'Potvrdi plaćanje pouzećem'
  }
  if (sending) {
    buttonText = 'Slanje...'
  }

  return (
    <form onSubmit={handleSubmit} className="border border-line rounded p-4 mt-6 max-w-md text-sm">
      <h2 className="font-semibold mb-3">Plaćanje</h2>

      <div className="flex gap-6 mb-4">
        <label className="flex items-center gap-2 cursor-pointer">
          <input type="radio" checked={method === 'CARD'} onChange={() => setMethod('CARD')} />
          Kartica
        </label>
        <label className="flex items-center gap-2 cursor-pointer">
          <input
            type="radio"
            checked={method === 'CASH_ON_DELIVERY'}
            onChange={() => setMethod('CASH_ON_DELIVERY')}
          />
          Pouzećem
        </label>
      </div>

      {method === 'CARD' && (
        <div className="flex flex-col gap-3">
          <FormField
            id="number"
            maxLength={23}
            label="Broj kartice"
            value={number}
            onChange={(e) => setNumber(e.target.value)}
            error={fieldErrors.number}
            autoComplete="cc-number"
          />
          <FormField
            id="holderName"
            maxLength={100}
            label="Ime na kartici"
            value={holderName}
            onChange={(e) => setHolderName(e.target.value)}
            error={fieldErrors.holderName}
            autoComplete="cc-name"
          />
          <div className="grid grid-cols-3 gap-3">
            <FormField
              id="expiryMonth"
              maxLength={2}
              label="Mesec"
              value={expiryMonth}
              onChange={(e) => setExpiryMonth(e.target.value)}
              error={fieldErrors.expiryMonth}
              autoComplete="cc-exp-month"
            />
            <FormField
              id="expiryYear"
              maxLength={4}
              label="Godina"
              value={expiryYear}
              onChange={(e) => setExpiryYear(e.target.value)}
              error={fieldErrors.expiryYear}
              autoComplete="cc-exp-year"
            />
            <FormField
              id="cvc"
              maxLength={4}
              label="CVC"
              value={cvc}
              onChange={(e) => setCvc(e.target.value)}
              error={fieldErrors.cvc}
              autoComplete="cc-csc"
            />
          </div>
        </div>
      )}

      {method === 'CASH_ON_DELIVERY' && (
        <p className="text-muted">Porudžbinu plaćate kuriru prilikom preuzimanja.</p>
      )}

      {error && <p className="text-red-600 mt-3">{error}</p>}

      <button
        type="submit"
        disabled={sending}
        className="mt-4 w-full bg-accent hover:bg-accent-dark text-white py-2 rounded disabled:opacity-60"
      >
        {buttonText}
      </button>
    </form>
  )
}

export default PaymentForm
