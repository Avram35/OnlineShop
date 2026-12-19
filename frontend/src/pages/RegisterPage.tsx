import { useState } from 'react'
import { Link, useNavigate } from 'react-router-dom'
import { useAuth } from '../hooks/useAuth'
import { ApiError } from '../api/client'
import FormField from '../components/ui/FormField'

function RegisterPage() {
  const { register } = useAuth()
  const navigate = useNavigate()

  const [form, setForm] = useState({
    firstName: '',
    lastName: '',
    email: '',
    password: '',
    confirmPassword: '',
  })
  const [fieldErrors, setFieldErrors] = useState<Record<string, string>>({})
  const [error, setError] = useState('')
  const [sending, setSending] = useState(false)

  function handleChange(e: React.ChangeEvent<HTMLInputElement>) {
    setForm({ ...form, [e.target.name]: e.target.value })
  }

  function validate() {
    const errors: Record<string, string> = {}
    const emailRegex = /^[^\s@]+@[^\s@]+\.[^\s@]+$/

    if (form.firstName.trim() === '') {
      errors.firstName = 'Unesite ime.'
    }
    if (form.lastName.trim() === '') {
      errors.lastName = 'Unesite prezime.'
    }
    if (!emailRegex.test(form.email)) {
      errors.email = 'Unesite ispravan email.'
    }
    if (form.password.length < 10) {
      errors.password = 'Lozinka mora imati najmanje 10 znakova.'
    }
    if (form.password !== form.confirmPassword) {
      errors.confirmPassword = 'Lozinke se ne poklapaju.'
    }
    return errors
  }

  async function handleSubmit(e: React.FormEvent) {
    e.preventDefault()
    setError('')

    const errors = validate()
    setFieldErrors(errors)
    if (Object.keys(errors).length > 0) {
      return
    }

    setSending(true)
    try {
      await register({
        firstName: form.firstName,
        lastName: form.lastName,
        email: form.email,
        password: form.password,
      })
      navigate('/')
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

  return (
    <div className="max-w-sm mx-auto">
      <h1 className="text-2xl font-bold">Registracija</h1>
      <p className="text-muted mt-1 text-sm">Sa nalogom imate istoriju porudžbina.</p>

      <form onSubmit={handleSubmit} noValidate className="mt-6 flex flex-col gap-4">
        <div className="grid grid-cols-2 gap-3">
          <FormField
            id="firstName"
            maxLength={60}
            label="Ime"
            autoComplete="given-name"
            value={form.firstName}
            onChange={handleChange}
            error={fieldErrors.firstName}
          />
          <FormField
            id="lastName"
            maxLength={60}
            label="Prezime"
            autoComplete="family-name"
            value={form.lastName}
            onChange={handleChange}
            error={fieldErrors.lastName}
          />
        </div>
        <FormField
          id="email"
          maxLength={254}
          label="Email"
          type="email"
          autoComplete="email"
          value={form.email}
          onChange={handleChange}
          error={fieldErrors.email}
        />
        <FormField
          id="password"
          maxLength={72}
          label="Lozinka"
          type="password"
          autoComplete="new-password"
          value={form.password}
          onChange={handleChange}
          error={fieldErrors.password}
        />
        <FormField
          id="confirmPassword"
          maxLength={72}
          label="Ponovite lozinku"
          type="password"
          autoComplete="new-password"
          value={form.confirmPassword}
          onChange={handleChange}
          error={fieldErrors.confirmPassword}
        />

        <p className="text-xs text-muted">
          Pravljenjem naloga prihvatate da čuvamo vaše ime, prezime i email.{' '}
          <Link to="/privatnost" className="underline">
            Privatnost i lični podaci
          </Link>
        </p>

        {error && (
          <p className="text-sm text-red-600 bg-red-50 border border-red-200 rounded px-3 py-2">{error}</p>
        )}

        <button
          type="submit"
          disabled={sending}
          className="bg-accent hover:bg-accent-dark disabled:opacity-60 text-white py-2 rounded font-medium"
        >
          {sending ? 'Slanje...' : 'Napravi nalog'}
        </button>
      </form>

      <p className="text-sm text-muted mt-6">
        Već imate nalog?{' '}
        <Link to="/prijava" className="text-ink underline">
          Prijavite se
        </Link>
      </p>
    </div>
  )
}

export default RegisterPage
