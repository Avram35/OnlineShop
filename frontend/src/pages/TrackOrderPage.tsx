import { useState } from 'react'
import { Link, useNavigate } from 'react-router-dom'
import { ApiError } from '../api/client'
import { trackOrder } from '../api/orders'
import FormField from '../components/ui/FormField'

function TrackOrderPage() {
  const navigate = useNavigate()
  const [number, setNumber] = useState('')
  const [email, setEmail] = useState('')
  const [error, setError] = useState('')
  const [sending, setSending] = useState(false)
  const [blocked, setBlocked] = useState(false)

  async function handleSubmit(e: React.FormEvent) {
    e.preventDefault()
    setError('')
    if (number.trim() === '' || email.trim() === '') {
      setError('Unesite broj porudžbine i email.')
      return
    }

    setSending(true)
    try {
      const order = await trackOrder(number.trim().toUpperCase(), email.trim())
      navigate('/porudzbina/' + order.id)
    } catch (err) {
      if (err instanceof ApiError) {
        setError(err.message)
        if (err.status === 429) {
          setBlocked(true)
          setTimeout(() => setBlocked(false), err.retryAfter * 1000)
        }
      } else {
        setError('Došlo je do greške.')
      }
      setSending(false)
    }
  }

  return (
    <div className="max-w-sm mx-auto py-8">
      <h1 className="text-2xl font-bold mb-2">Praćenje porudžbine</h1>
      <p className="text-sm text-muted mb-6">
        Unesite broj porudžbine (npr. PO-2026-K7M2QX9R) i email adresu koju ste uneli pri poručivanju.
      </p>

      <form onSubmit={handleSubmit} className="flex flex-col gap-4">
        <FormField id="number" maxLength={20} label="Broj porudžbine" value={number} onChange={(e) => setNumber(e.target.value)} />
        <FormField
          id="email"
          maxLength={254}
          label="Email"
          type="email"
          value={email}
          onChange={(e) => setEmail(e.target.value)}
          autoComplete="email"
        />

        {error && <p className="text-sm text-red-600">{error}</p>}

        <button
          type="submit"
          disabled={sending || blocked}
          className="bg-accent hover:bg-accent-dark text-white py-2 rounded disabled:opacity-60"
        >
          {sending ? 'Traženje...' : 'Pronađi porudžbinu'}
        </button>
      </form>

      <p className="text-sm text-muted mt-6">
        Poručili ste sa nalogom?{' '}
        <Link to="/prijava" className="text-ink underline">
          Prijavite se
        </Link>{' '}
        i porudžbinu pronađite u delu Moje porudžbine.
      </p>
    </div>
  )
}

export default TrackOrderPage
