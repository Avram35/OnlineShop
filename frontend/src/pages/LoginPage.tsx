import { useState } from 'react'
import { Link, useLocation, useNavigate } from 'react-router-dom'
import { useAuth } from '../hooks/useAuth'
import { ApiError } from '../api/client'
import FormField from '../components/ui/FormField'

function LoginPage() {
  const { login, loginSecondStep } = useAuth()
  const navigate = useNavigate()
  const location = useLocation()

  const [email, setEmail] = useState('')
  const [password, setPassword] = useState('')
  const [code, setCode] = useState('')
  const [codeStep, setCodeStep] = useState(false)
  const [error, setError] = useState('')
  const [sending, setSending] = useState(false)
  const [blocked, setBlocked] = useState(false)

  function goNext() {
    if (location.state && location.state.from) {
      navigate(location.state.from)
    } else {
      navigate('/')
    }
  }

  function showError(err: unknown) {
    if (err instanceof ApiError) {
      if (err.fields.code) {
        setError(err.fields.code)
      } else {
        setError(err.message)
      }
      if (err.status === 429) {
        setBlocked(true)
        setTimeout(() => setBlocked(false), err.retryAfter * 1000)
      }
    } else {
      setError('Došlo je do greške.')
    }
  }

  async function handleSubmit(e: React.FormEvent) {
    e.preventDefault()
    setError('')

    if (email.trim() === '' || password === '') {
      setError('Unesite email i lozinku.')
      return
    }

    setSending(true)
    try {
      const needsCode = await login(email, password)
      if (needsCode) {
        setCodeStep(true)
        setCode('')
      } else {
        goNext()
      }
    } catch (err) {
      showError(err)
    }
    setSending(false)
  }

  async function handleCodeSubmit(e: React.FormEvent) {
    e.preventDefault()
    setError('')

    if (code.trim() === '') {
      setError('Unesite kod.')
      return
    }

    setSending(true)
    try {
      await loginSecondStep(code.trim())
      goNext()
    } catch (err) {
      if (err instanceof ApiError && err.status === 401) {
        backToPassword()
        setError('Prijava je istekla. Unesite ponovo lozinku.')
      } else {
        showError(err)
      }
    }
    setSending(false)
  }

  function backToPassword() {
    setCodeStep(false)
    setPassword('')
    setCode('')
    setError('')
  }

  if (codeStep) {
    return (
      <div className="max-w-sm mx-auto">
        <h1 className="text-2xl font-bold">Dvofaktorska prijava</h1>
        <p className="text-muted mt-1 text-sm">
          Unesite šestocifreni kod iz aplikacije za autentifikaciju ili jedan od rezervnih kodova.
        </p>

        <form onSubmit={handleCodeSubmit} noValidate className="mt-6 flex flex-col gap-4">
          <FormField
            id="code"
            maxLength={20}
            label="Kod"
            autoComplete="one-time-code"
            value={code}
            onChange={(e) => setCode(e.target.value)}
          />

          {error && (
            <p className="text-sm text-red-600 bg-red-50 border border-red-200 rounded px-3 py-2">{error}</p>
          )}

          <button
            type="submit"
            disabled={sending || blocked}
            className="bg-accent hover:bg-accent-dark disabled:opacity-60 text-white py-2 rounded font-medium"
          >
            {sending ? 'Provera...' : 'Potvrdi'}
          </button>
        </form>

        <button type="button" onClick={backToPassword} className="text-sm text-muted hover:text-ink mt-6">
          Nazad na prijavu
        </button>
      </div>
    )
  }

  return (
    <div className="max-w-sm mx-auto">
      <h1 className="text-2xl font-bold">Prijava</h1>
      <p className="text-muted mt-1 text-sm">Prijavite se da biste videli svoje porudžbine.</p>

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
        <div>
          <FormField
            id="password"
            maxLength={72}
            label="Lozinka"
            type="password"
            autoComplete="current-password"
            value={password}
            onChange={(e) => setPassword(e.target.value)}
          />
          <Link to="/zaboravljena-lozinka" className="inline-block mt-1 text-sm text-muted hover:text-ink">
            Zaboravili ste lozinku?
          </Link>
        </div>

        {error && (
          <p className="text-sm text-red-600 bg-red-50 border border-red-200 rounded px-3 py-2">{error}</p>
        )}

        <button
          type="submit"
          disabled={sending || blocked}
          className="bg-accent hover:bg-accent-dark disabled:opacity-60 text-white py-2 rounded font-medium"
        >
          {sending ? 'Prijavljivanje...' : 'Prijavi se'}
        </button>
      </form>

      <p className="text-sm text-muted mt-6">
        Nemate nalog?{' '}
        <Link to="/registracija" className="text-ink underline">
          Registrujte se
        </Link>
      </p>
    </div>
  )
}

export default LoginPage
