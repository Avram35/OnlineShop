import { useState } from 'react'
import { Link, useSearchParams } from 'react-router-dom'
import { confirmPasswordReset } from '../api/auth'
import { ApiError } from '../api/client'
import FormField from '../components/ui/FormField'

function ResetPasswordPage() {
  const [params] = useSearchParams()
  const token = params.get('token') || ''

  const [password, setPassword] = useState('')
  const [password2, setPassword2] = useState('')
  const [fieldErrors, setFieldErrors] = useState<Record<string, string>>({})
  const [error, setError] = useState('')
  const [done, setDone] = useState(false)
  const [sending, setSending] = useState(false)

  async function handleSubmit(e: React.FormEvent) {
    e.preventDefault()
    setError('')

    const errors: Record<string, string> = {}
    if (password.length < 10) {
      errors.newPassword = 'Lozinka mora imati bar 10 znakova.'
    }
    if (password2 !== password) {
      errors.password2 = 'Lozinke se ne poklapaju.'
    }
    setFieldErrors(errors)
    if (Object.keys(errors).length > 0) {
      return
    }

    setSending(true)
    try {
      await confirmPasswordReset(token, password)
      setDone(true)
    } catch (err) {
      if (err instanceof ApiError) {
        setError(err.message)
        setFieldErrors(err.fields)
      } else {
        setError('Došlo je do greške.')
      }
    }
    setSending(false)
  }

  if (token === '') {
    return (
      <div className="max-w-sm mx-auto">
        <h1 className="text-2xl font-bold">Neispravan link</h1>
        <p className="text-muted mt-3 text-sm">Link za novu lozinku nije potpun. Zatražite novi link.</p>
        <Link to="/zaboravljena-lozinka" className="inline-block mt-6 text-sm text-ink underline">
          Zatraži novi link
        </Link>
      </div>
    )
  }

  if (done) {
    return (
      <div className="max-w-sm mx-auto">
        <h1 className="text-2xl font-bold">Lozinka je promenjena</h1>
        <p className="text-muted mt-3 text-sm">Sada možete da se prijavite sa novom lozinkom.</p>
        <Link
          to="/prijava"
          className="inline-block mt-6 bg-accent hover:bg-accent-dark text-white px-4 py-2 rounded text-sm font-medium"
        >
          Prijavi se
        </Link>
      </div>
    )
  }

  return (
    <div className="max-w-sm mx-auto">
      <h1 className="text-2xl font-bold">Nova lozinka</h1>
      <p className="text-muted mt-1 text-sm">Lozinka mora imati najmanje 10 znakova.</p>

      <form onSubmit={handleSubmit} noValidate className="mt-6 flex flex-col gap-4">
        <FormField
          id="newPassword"
          maxLength={72}
          label="Nova lozinka"
          type="password"
          autoComplete="new-password"
          value={password}
          onChange={(e) => setPassword(e.target.value)}
          error={fieldErrors.newPassword}
        />
        <FormField
          id="password2"
          maxLength={72}
          label="Ponovite lozinku"
          type="password"
          autoComplete="new-password"
          value={password2}
          onChange={(e) => setPassword2(e.target.value)}
          error={fieldErrors.password2}
        />

        {error && (
          <p className="text-sm text-red-600 bg-red-50 border border-red-200 rounded px-3 py-2">
            {error}{' '}
            <Link to="/zaboravljena-lozinka" className="underline">
              Zatraži novi link
            </Link>
          </p>
        )}

        <button
          type="submit"
          disabled={sending}
          className="bg-accent hover:bg-accent-dark disabled:opacity-60 text-white py-2 rounded font-medium"
        >
          {sending ? 'Čuvanje...' : 'Sačuvaj lozinku'}
        </button>
      </form>
    </div>
  )
}

export default ResetPasswordPage
