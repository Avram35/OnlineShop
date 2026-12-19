import { useState } from 'react'
import { Link, useNavigate } from 'react-router-dom'
import { ApiError } from '../api/client'
import { createOrder } from '../api/orders'
import type { UnavailableItem } from '../api/types'
import FormField from '../components/ui/FormField'
import { useAuth } from '../hooks/useAuth'
import { useCart } from '../hooks/useCart'
import { formatPrice } from '../utils/format'

function CheckoutPage() {
  const { user } = useAuth()
  const { cart, reloadCart } = useCart()
  const navigate = useNavigate()

  let startName = ''
  if (user) {
    startName = user.firstName + ' ' + user.lastName
  }

  const [recipientName, setRecipientName] = useState(startName)
  const [phone, setPhone] = useState('')
  const [address, setAddress] = useState('')
  const [email, setEmail] = useState('')
  const [fieldErrors, setFieldErrors] = useState<Record<string, string>>({})
  const [error, setError] = useState('')
  const [unavailable, setUnavailable] = useState<UnavailableItem[]>([])
  const [sending, setSending] = useState(false)

  async function handleSubmit(e: React.FormEvent) {
    e.preventDefault()
    setError('')
    setUnavailable([])

    const errors: Record<string, string> = {}
    if (recipientName.trim().length < 2) {
      errors.recipientName = 'Unesite ime i prezime primaoca.'
    }
    const phoneRegex = /^[+]?[0-9 /-]{6,20}$/
    if (!phoneRegex.test(phone.trim())) {
      errors.phone = 'Unesite ispravan broj telefona.'
    }
    if (address.trim() === '') {
      errors.address = 'Unesite adresu.'
    }
    const emailRegex = /^[^\s@]+@[^\s@]+\.[^\s@]+$/
    if (!user && !emailRegex.test(email.trim())) {
      errors.email = 'Unesite ispravan email.'
    }
    setFieldErrors(errors)
    if (Object.keys(errors).length > 0) {
      return
    }

    const data = {
      recipientName: recipientName.trim(),
      phone: phone.trim(),
      address: address.trim(),
      email: user ? undefined : email.trim(),
    }

    setSending(true)
    try {
      const order = await createOrder(data)
      await reloadCart().catch(() => null)
      navigate('/porudzbina/' + order.id)
    } catch (err) {
      if (err instanceof ApiError) {
        setError(err.message)
        setFieldErrors(err.fields)
        setUnavailable(err.unavailable)
      } else {
        setError('Došlo je do greške.')
      }
      setSending(false)
    }
  }

  if (!cart) {
    return <p className="text-muted">Učitavanje...</p>
  }

  if (cart.items.length === 0) {
    return (
      <div className="text-center py-16">
        <h1 className="text-2xl font-bold">Korpa je prazna</h1>
        <p className="text-muted mt-2">Dodajte proizvode u korpu pre poručivanja.</p>
        <Link to="/katalog" className="inline-block mt-6 bg-accent hover:bg-accent-dark text-white px-4 py-2 rounded">
          Idi na katalog
        </Link>
      </div>
    )
  }

  return (
    <div className="grid gap-8 md:grid-cols-[1fr_320px]">
      <div>
        <h1 className="text-2xl font-bold mb-6">Poručivanje</h1>

        {error && <p className="text-red-600 mb-2">{error}</p>}

        {unavailable.length > 0 && (
          <div className="border border-red-300 bg-red-50 rounded p-3 mb-4 text-sm">
            <p className="font-medium mb-1">Ovih proizvoda nema dovoljno na stanju:</p>
            <ul className="list-disc ml-5">
              {unavailable.map((item) => (
                <li key={item.productId}>
                  {item.name} (dostupno: {item.available})
                </li>
              ))}
            </ul>
            <Link to="/korpa" className="underline mt-2 inline-block">
              Izmeni korpu
            </Link>
          </div>
        )}

        <form onSubmit={handleSubmit} className="flex flex-col gap-4 max-w-md">
          <FormField
            id="recipientName"
            maxLength={120}
            label="Ime i prezime primaoca"
            value={recipientName}
            onChange={(e) => setRecipientName(e.target.value)}
            error={fieldErrors.recipientName}
            autoComplete="name"
          />
          <FormField
            id="phone"
            maxLength={20}
            label="Telefon"
            type="tel"
            value={phone}
            onChange={(e) => setPhone(e.target.value)}
            error={fieldErrors.phone}
            autoComplete="tel"
          />
          <FormField
            id="address"
            maxLength={500}
            label="Adresa za dostavu"
            value={address}
            onChange={(e) => setAddress(e.target.value)}
            error={fieldErrors.address}
            autoComplete="street-address"
          />
          {!user && (
            <FormField
              id="email"
              maxLength={254}
              label="Email (za obaveštenja o porudžbini)"
              type="email"
              value={email}
              onChange={(e) => setEmail(e.target.value)}
              error={fieldErrors.email}
              autoComplete="email"
            />
          )}

          <p className="text-xs text-muted">
            Podatke koristimo samo za dostavu ove porudžbine.{' '}
            <Link to="/privatnost" className="underline">
              Privatnost i lični podaci
            </Link>
          </p>

          <button
            type="submit"
            disabled={sending}
            className="bg-accent hover:bg-accent-dark text-white py-2 rounded disabled:opacity-60"
          >
            {sending ? 'Slanje...' : 'Potvrdi porudžbinu'}
          </button>
        </form>
      </div>

      <aside className="border border-line rounded p-4 h-fit text-sm">
        <h2 className="font-semibold mb-3">Pregled porudžbine</h2>
        <ul className="flex flex-col gap-2 mb-4">
          {cart.items.map((item) => (
            <li key={item.id} className="flex justify-between gap-3">
              <span>
                {item.name} x {item.quantity}
              </span>
              <span className="whitespace-nowrap">{formatPrice(item.amount)}</span>
            </li>
          ))}
        </ul>
        <div className="border-t border-line pt-3 flex flex-col gap-1">
          <div className="flex justify-between">
            <span className="text-muted">Proizvodi</span>
            <span>{formatPrice(cart.subtotal)}</span>
          </div>
          <div className="flex justify-between">
            <span className="text-muted">Dostava</span>
            <span>{formatPrice(cart.shippingFee)}</span>
          </div>
          <div className="flex justify-between font-bold text-base mt-1">
            <span>Ukupno</span>
            <span>{formatPrice(cart.total)}</span>
          </div>
        </div>
      </aside>
    </div>
  )
}

export default CheckoutPage
