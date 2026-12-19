import { useState } from 'react'
import { Link } from 'react-router-dom'
import { requestPasswordReset } from '../api/auth'
import { ApiError } from '../api/client'
import FormField from '../components/ui/FormField'

function ForgotPasswordPage() {
  const [email, setEmail] = useState('')
  const [error, setError] = useState('')
  const [sent, setSent] = useState(false)
  const [sending, setSending] = useState(false)

  async function handleSubmit(e: React.FormEvent) {
    e.preventDefault()
    setError('')

    const emailRegex = /^[^\s@]+@[^\s@]+\.[^\s@]+$/
    if (!emailRegex.test(email.trim())) {
      setError('Unesite ispravan email.')
      return
    }

    setSending(true)
    try {
      await requestPasswordReset(email.trim())
      setSent(true)
    } catch (err) {
      if (err instanceof ApiError) {
        setError(err.message)
      } else {
        setError('Došlo je do greške.')
      }
    }
    setSending(false)
  }

  if (sent) {
    return (
      <div className="max-w-sm mx-auto">
        <h1 className="text-2xl font-bold">Proverite email</h1>
        <p className="text-muted mt-3 text-sm">
          Ako nalog sa adresom <span className="text-ink font-medium">{email.trim()}</span> postoji, poslali smo link za
          novu lozinku. Link važi sat vremena.
        </p>
        <Link to="/prijava" className="inline-block mt-6 text-sm text-ink underline">
          Nazad na prijavu
        </Link>
      </div>
    )
  }

  return (
    <div className="max-w-sm mx-auto">
      <h1 className="text-2xl font-bold">Zaboravljena lozinka</h1>
      <p className="text-muted mt-1 text-sm">Unesite email naloga i poslaćemo vam link za novu lozinku.</p>

      <form onSubmit={handleSubmit} noValidate className="mt-6 flex flex-col gap-4">
        <FormField
          id="email"
          maxLength={254}
          label="Email"
          type="email"
          autoComplete="email"
          value={email}
          onChange={(e) => setEmail(e.target.value)}
        />

        {error && (
          <p className="text-sm text-red-600 bg-red-50 border border-red-200 rounded px-3 py-2">{error}</p>
        )}

        <button
          type="submit"
          disabled={sending}
          className="bg-accent hover:bg-accent-dark disabled:opacity-60 text-white py-2 rounded font-medium"
        >
          {sending ? 'Slanje...' : 'Pošalji link'}
        </button>
      </form>

      <p className="text-sm text-muted mt-6">
        Setili ste se lozinke?{' '}
        <Link to="/prijava" className="text-ink underline">
          Prijavite se
        </Link>
      </p>
    </div>
  )
}

export default ForgotPasswordPage
