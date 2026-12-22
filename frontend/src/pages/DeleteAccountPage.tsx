import { useState } from 'react'
import { useNavigate } from 'react-router-dom'
import { useAuth } from '../hooks/useAuth'
import { ApiError } from '../api/client'
import FormField from '../components/ui/FormField'
import ConfirmDialog from '../components/ui/ConfirmDialog'
import type { ConfirmRequest } from '../components/ui/ConfirmDialog'

function DeleteAccountPage() {
  const { deleteAccount } = useAuth()
  const navigate = useNavigate()

  const [password, setPassword] = useState('')
  const [fieldError, setFieldError] = useState('')
  const [error, setError] = useState('')
  const [sending, setSending] = useState(false)
  const [blocked, setBlocked] = useState(false)
  const [confirm, setConfirm] = useState<ConfirmRequest | null>(null)

  async function removeAccount() {
    setSending(true)
    try {
      await deleteAccount(password)
      navigate('/')
    } catch (err) {
      if (err instanceof ApiError && err.fields.password) {
        setFieldError(err.fields.password)
      } else if (err instanceof ApiError) {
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

  function handleSubmit(e: React.FormEvent) {
    e.preventDefault()
    setError('')
    if (password === '') {
      setFieldError('Unesite lozinku.')
      return
    }
    setFieldError('')
    setConfirm({
      title: 'Brisanje naloga',
      message: 'Da li ste sigurni? Nalog ne može da se vrati.',
      confirmText: 'Obriši nalog',
      danger: true,
      action: removeAccount,
    })
  }

  return (
    <div className="max-w-sm mx-auto">
      <h1 className="text-2xl font-bold">Brisanje naloga</h1>
      <p className="text-sm text-red-700 bg-red-50 border border-red-200 rounded px-3 py-2 mt-4">
        Brisanje je trajno. Gubite pregled porudžbina i mogućnost povraćaja preko sajta.
      </p>
      <p className="text-muted mt-4 text-sm">
        Vaše ime, email, adresa i telefon biće uklonjeni. Podaci o porudžbinama ostaju bez ličnih podataka, jer su
        potrebni za knjigovodstvo.
      </p>

      <form onSubmit={handleSubmit} noValidate className="mt-6 flex flex-col gap-4">
        <FormField
          id="password"
          maxLength={72}
          label="Lozinka"
          type="password"
          autoComplete="current-password"
          value={password}
          onChange={(e) => setPassword(e.target.value)}
          error={fieldError}
        />

        {error && (
          <p className="text-sm text-red-600 bg-red-50 border border-red-200 rounded px-3 py-2">{error}</p>
        )}

        <button
          type="submit"
          disabled={sending || blocked}
          className="bg-red-600 hover:bg-red-700 disabled:opacity-60 text-white py-2 rounded font-medium"
        >
          {sending ? 'Brisanje...' : 'Obriši nalog'}
        </button>
      </form>

      {confirm && <ConfirmDialog request={confirm} onClose={() => setConfirm(null)} />}
    </div>
  )
}

export default DeleteAccountPage
