import { useEffect, useState } from 'react'
import { QRCodeSVG } from 'qrcode.react'
import {
  disableTwoFactor,
  enableTwoFactor,
  getTwoFactorStatus,
  newBackupCodes,
  startTwoFactorSetup,
  type TwoFactorSetup,
  type TwoFactorStatus,
} from '../api/admin'
import { ApiError } from '../api/client'
import AdminMenu from '../components/layout/AdminMenu'
import FormField from '../components/ui/FormField'
import ConfirmDialog from '../components/ui/ConfirmDialog'
import type { ConfirmRequest } from '../components/ui/ConfirmDialog'

function AdminTwoFactorPage() {
  const [status, setStatus] = useState<TwoFactorStatus | null>(null)
  const [setup, setSetup] = useState<TwoFactorSetup | null>(null)
  const [backupCodes, setBackupCodes] = useState<string[]>([])
  const [password, setPassword] = useState('')
  const [code, setCode] = useState('')
  const [fieldErrors, setFieldErrors] = useState<Record<string, string>>({})
  const [error, setError] = useState('')
  const [sending, setSending] = useState(false)
  const [confirm, setConfirm] = useState<ConfirmRequest | null>(null)

  useEffect(() => {
    loadStatus()
  }, [])

  function loadStatus() {
    getTwoFactorStatus()
      .then((data) => setStatus(data))
      .catch(() => setError('Podešavanja trenutno ne mogu da se učitaju.'))
  }

  function clearForm() {
    setPassword('')
    setCode('')
    setFieldErrors({})
    setError('')
  }

  function showError(err: unknown) {
    if (err instanceof ApiError && Object.keys(err.fields).length > 0) {
      setFieldErrors(err.fields)
    } else if (err instanceof ApiError) {
      setError(err.message)
    } else {
      setError('Došlo je do greške.')
    }
  }

  async function handleSetup(e: React.FormEvent) {
    e.preventDefault()
    setError('')
    if (password === '') {
      setFieldErrors({ password: 'Unesite lozinku.' })
      return
    }
    setFieldErrors({})
    setSending(true)
    try {
      const data = await startTwoFactorSetup(password)
      setSetup(data)
      clearForm()
    } catch (err) {
      showError(err)
    }
    setSending(false)
  }

  async function handleEnable(e: React.FormEvent) {
    e.preventDefault()
    setError('')
    if (code.trim() === '') {
      setFieldErrors({ code: 'Unesite kod iz aplikacije.' })
      return
    }
    setFieldErrors({})
    setSending(true)
    try {
      const data = await enableTwoFactor(code.trim())
      setBackupCodes(data.backupCodes)
      setSetup(null)
      clearForm()
      loadStatus()
    } catch (err) {
      showError(err)
    }
    setSending(false)
  }

  function checkConfirmForm() {
    const errors: Record<string, string> = {}
    if (password === '') {
      errors.password = 'Unesite lozinku.'
    }
    if (code.trim() === '') {
      errors.code = 'Unesite kod iz aplikacije.'
    }
    setFieldErrors(errors)
    setError('')
    return Object.keys(errors).length === 0
  }

  async function createNewCodes() {
    setSending(true)
    try {
      const data = await newBackupCodes(password, code.trim())
      setBackupCodes(data.backupCodes)
      clearForm()
      loadStatus()
    } catch (err) {
      showError(err)
    }
    setSending(false)
  }

  async function disable() {
    setSending(true)
    try {
      await disableTwoFactor(password, code.trim())
      clearForm()
      loadStatus()
    } catch (err) {
      showError(err)
    }
    setSending(false)
  }

  function askNewCodes() {
    if (!checkConfirmForm()) {
      return
    }
    setConfirm({
      title: 'Novi rezervni kodovi',
      message: 'Stari rezervni kodovi više neće važiti.',
      confirmText: 'Napravi nove',
      action: createNewCodes,
    })
  }

  function askDisable() {
    if (!checkConfirmForm()) {
      return
    }
    setConfirm({
      title: 'Isključivanje dvofaktorske prijave',
      message: 'Za prijavu će ponovo biti dovoljna samo lozinka.',
      confirmText: 'Isključi',
      danger: true,
      action: disable,
    })
  }

  function cancelSetup() {
    setSetup(null)
    clearForm()
  }

  let content
  if (status === null) {
    content = error ? <p className="text-red-600">{error}</p> : <p className="text-muted">Učitavanje...</p>
  } else if (backupCodes.length > 0) {
    content = (
      <div className="border border-line rounded p-4">
        <h2 className="font-semibold">Rezervni kodovi</h2>
        <p className="text-sm text-muted mt-1">
          Sačuvajte ove kodove na sigurnom mestu. Svaki može da se iskoristi jednom, ako nemate telefon uz sebe. Kodovi
          se prikazuju samo sada.
        </p>
        <ul className="grid grid-cols-2 gap-2 mt-4 font-mono text-sm">
          {backupCodes.map((backupCode) => (
            <li key={backupCode} className="bg-surface border border-line rounded px-3 py-2 text-center">
              {backupCode}
            </li>
          ))}
        </ul>
        <button
          type="button"
          onClick={() => setBackupCodes([])}
          className="mt-4 bg-accent hover:bg-accent-dark text-white px-4 py-2 rounded font-medium"
        >
          Sačuvao sam kodove
        </button>
      </div>
    )
  } else if (setup !== null) {
    content = (
      <div className="flex flex-col gap-4">
        <p className="text-sm">
          1. Otvorite Google Authenticator ili sličnu aplikaciju i skenirajte QR kod.
        </p>
        <div className="bg-white border border-line rounded p-4 self-start">
          <QRCodeSVG value={setup.otpauthUri} size={192} />
        </div>
        <p className="text-sm text-muted">
          Ako ne možete da skenirate, unesite ključ ručno:
          <span className="block font-mono text-ink break-all mt-1">{setup.secret}</span>
        </p>
        <form onSubmit={handleEnable} noValidate className="flex flex-col gap-4">
          <p className="text-sm">2. Unesite šestocifreni kod koji aplikacija prikazuje.</p>
          <FormField
            id="code"
            maxLength={20}
            label="Kod"
            autoComplete="one-time-code"
            value={code}
            onChange={(e) => setCode(e.target.value)}
            error={fieldErrors.code}
          />
          {error && (
            <p className="text-sm text-red-600 bg-red-50 border border-red-200 rounded px-3 py-2">{error}</p>
          )}
          <div className="flex gap-2">
            <button
              type="submit"
              disabled={sending}
              className="bg-accent hover:bg-accent-dark disabled:opacity-60 text-white px-4 py-2 rounded font-medium"
            >
              {sending ? 'Provera...' : 'Uključi'}
            </button>
            <button type="button" onClick={cancelSetup} className="border border-line rounded px-4 py-2 hover:border-ink">
              Odustani
            </button>
          </div>
        </form>
      </div>
    )
  } else if (!status.enabled) {
    content = (
      <form onSubmit={handleSetup} noValidate className="flex flex-col gap-4">
        {status.required && (
          <p className="text-sm text-amber-800 bg-amber-50 border border-amber-200 rounded px-3 py-2">
            Za admin nalog dvofaktorska prijava je obavezna. Dok je ne uključite, ostale admin stranice nisu dostupne.
          </p>
        )}
        <p className="text-sm text-muted">
          Posle lozinke tražiće se i kod iz aplikacije na telefonu. Za početak potvrdite lozinku.
        </p>
        <FormField
          id="password"
          maxLength={72}
          label="Lozinka"
          type="password"
          autoComplete="current-password"
          value={password}
          onChange={(e) => setPassword(e.target.value)}
          error={fieldErrors.password}
        />
        {error && (
          <p className="text-sm text-red-600 bg-red-50 border border-red-200 rounded px-3 py-2">{error}</p>
        )}
        <button
          type="submit"
          disabled={sending}
          className="bg-accent hover:bg-accent-dark disabled:opacity-60 text-white py-2 rounded font-medium"
        >
          {sending ? 'Provera...' : 'Nastavi'}
        </button>
      </form>
    )
  } else {
    content = (
      <div className="flex flex-col gap-4">
        <p className="text-sm text-green-700 bg-green-50 border border-green-200 rounded px-3 py-2">
          Dvofaktorska prijava je uključena. Preostalo rezervnih kodova: {status.backupCodesLeft}.
        </p>
        <p className="text-sm text-muted">
          Za nove rezervne kodove ili isključivanje unesite lozinku i kod iz aplikacije.
        </p>
        <FormField
          id="password"
          maxLength={72}
          label="Lozinka"
          type="password"
          autoComplete="current-password"
          value={password}
          onChange={(e) => setPassword(e.target.value)}
          error={fieldErrors.password}
        />
        <FormField
          id="code"
          maxLength={20}
          label="Kod"
          autoComplete="one-time-code"
          value={code}
          onChange={(e) => setCode(e.target.value)}
          error={fieldErrors.code}
        />
        {error && (
          <p className="text-sm text-red-600 bg-red-50 border border-red-200 rounded px-3 py-2">{error}</p>
        )}
        <div className="flex flex-wrap gap-2">
          <button
            type="button"
            onClick={askNewCodes}
            disabled={sending}
            className="bg-accent hover:bg-accent-dark disabled:opacity-60 text-white px-4 py-2 rounded font-medium"
          >
            Novi rezervni kodovi
          </button>
          {!status.required && (
            <button
              type="button"
              onClick={askDisable}
              disabled={sending}
              className="border border-red-600 text-red-600 hover:bg-red-50 disabled:opacity-60 px-4 py-2 rounded font-medium"
            >
              Isključi
            </button>
          )}
        </div>
      </div>
    )
  }

  return (
    <div>
      <AdminMenu />
      <div className="max-w-sm">
        <h1 className="text-2xl font-bold mb-5">Dvofaktorska prijava</h1>
        {content}
      </div>
      {confirm && <ConfirmDialog request={confirm} onClose={() => setConfirm(null)} />}
    </div>
  )
}

export default AdminTwoFactorPage
