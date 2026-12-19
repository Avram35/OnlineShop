import { useState } from 'react'
import { changePassword } from '../api/auth'
import { ApiError } from '../api/client'
import FormField from '../components/ui/FormField'

function ChangePasswordPage() {
  const [currentPassword, setCurrentPassword] = useState('')
  const [password, setPassword] = useState('')
  const [password2, setPassword2] = useState('')
  const [fieldErrors, setFieldErrors] = useState<Record<string, string>>({})
  const [error, setError] = useState('')
  const [success, setSuccess] = useState(false)
  const [sending, setSending] = useState(false)

  async function handleSubmit(e: React.FormEvent) {
    e.preventDefault()
    setError('')
    setSuccess(false)

    const errors: Record<string, string> = {}
    if (currentPassword === '') {
      errors.currentPassword = 'Unesite trenutnu lozinku.'
    }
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
      await changePassword(currentPassword, password)
      setSuccess(true)
      setCurrentPassword('')
      setPassword('')
      setPassword2('')
    } catch (err) {
      if (err instanceof ApiError && Object.keys(err.fields).length > 0) {
        setFieldErrors(err.fields)
      } else if (err instanceof ApiError) {
        setError(err.message)
      } else {
        setError('Došlo je do greške.')
      }
    }
    setSending(false)
  }

  return (
    <div className="max-w-sm mx-auto">
      <h1 className="text-2xl font-bold">Promena lozinke</h1>
      <p className="text-muted mt-1 text-sm">Posle promene bićete odjavljeni sa ostalih uređaja.</p>

      <form onSubmit={handleSubmit} noValidate className="mt-6 flex flex-col gap-4">
        <FormField
          id="currentPassword"
          maxLength={72}
          label="Trenutna lozinka"
          type="password"
          autoComplete="current-password"
          value={currentPassword}
          onChange={(e) => setCurrentPassword(e.target.value)}
          error={fieldErrors.currentPassword}
        />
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
          label="Ponovite novu lozinku"
          type="password"
          autoComplete="new-password"
          value={password2}
          onChange={(e) => setPassword2(e.target.value)}
          error={fieldErrors.password2}
        />

        {error && (
          <p className="text-sm text-red-600 bg-red-50 border border-red-200 rounded px-3 py-2">{error}</p>
        )}
        {success && (
          <p className="text-sm text-green-700 bg-green-50 border border-green-200 rounded px-3 py-2">
            Lozinka je uspešno promenjena.
          </p>
        )}

        <button
          type="submit"
          disabled={sending}
          className="bg-accent hover:bg-accent-dark disabled:opacity-60 text-white py-2 rounded font-medium"
        >
          {sending ? 'Čuvanje...' : 'Promeni lozinku'}
        </button>
      </form>
    </div>
  )
}

export default ChangePasswordPage
