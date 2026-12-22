import { useEffect, useState } from 'react'
import { getAuditLog, type AuditLogItem } from '../api/admin'
import AdminMenu from '../components/layout/AdminMenu'
import Dropdown from '../components/ui/Dropdown'
import Pagination from '../components/ui/Pagination'
import { formatDate } from '../utils/format'

const actionOptions = [
  { value: 'ACCOUNT_REGISTERED', label: 'Registracija' },
  { value: 'LOGIN_SUCCESS', label: 'Uspešna prijava' },
  { value: 'LOGIN_FAILED', label: 'Neuspešna prijava' },
  { value: 'PASSWORD_RESET_REQUESTED', label: 'Zahtev za novu lozinku' },
  { value: 'PASSWORD_RESET', label: 'Postavljena nova lozinka' },
  { value: 'PASSWORD_CHANGED', label: 'Promena lozinke' },
  { value: 'TWO_FACTOR_FAILED', label: 'Pogrešan 2FA kod' },
  { value: 'TWO_FACTOR_ENABLED', label: 'Uključena 2FA' },
  { value: 'TWO_FACTOR_DISABLED', label: 'Isključena 2FA' },
  { value: 'BACKUP_CODES_CREATED', label: 'Novi rezervni kodovi' },
  { value: 'BACKUP_CODE_USED', label: 'Iskorišćen rezervni kod' },
  { value: 'ROLE_CHANGED', label: 'Promena uloge' },
  { value: 'ACCOUNT_ACTIVE_CHANGED', label: 'Blokiranje ili aktiviranje naloga' },
  { value: 'ACCOUNT_DELETED', label: 'Brisanje naloga' },
  { value: 'PRODUCT_CREATED', label: 'Novi proizvod' },
  { value: 'PRODUCT_UPDATED', label: 'Izmena proizvoda' },
  { value: 'STOCK_CHANGED', label: 'Promena zaliha' },
  { value: 'CATEGORY_CREATED', label: 'Nova kategorija' },
  { value: 'CATEGORY_UPDATED', label: 'Izmena kategorije' },
  { value: 'ATTRIBUTE_CREATED', label: 'Nova karakteristika' },
  { value: 'ATTRIBUTE_UPDATED', label: 'Izmena karakteristike' },
]

function actionLabel(action: string) {
  for (const o of actionOptions) {
    if (o.value === action) {
      return o.label
    }
  }
  return action
}

function valueText(text: string) {
  try {
    const data = JSON.parse(text)
    if (data !== null && typeof data === 'object') {
      const parts = []
      for (const key of Object.keys(data)) {
        parts.push(key + ': ' + data[key])
      }
      return parts.join(', ')
    }
  } catch {
    return text
  }
  return text
}

function changeText(item: AuditLogItem) {
  if (item.oldValue && item.newValue) {
    return valueText(item.oldValue) + ' → ' + valueText(item.newValue)
  }
  if (item.newValue) {
    return valueText(item.newValue)
  }
  if (item.oldValue) {
    return valueText(item.oldValue)
  }
  return '-'
}

function AdminAuditLogPage() {
  const [items, setItems] = useState<AuditLogItem[]>([])
  const [action, setAction] = useState('')
  const [userIdInput, setUserIdInput] = useState('')
  const [userId, setUserId] = useState('')
  const [page, setPage] = useState(0)
  const [totalPages, setTotalPages] = useState(0)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  const [inputError, setInputError] = useState('')

  useEffect(() => {
    getAuditLog(action, userId, page)
      .then((data) => {
        setItems(data.items)
        setTotalPages(data.totalPages)
        setError('')
        setLoading(false)
      })
      .catch(() => {
        setError('Evidencija trenutno ne može da se učita.')
        setLoading(false)
      })
  }, [action, userId, page])

  function handleActionFilter(value: string) {
    if (value === action) {
      return
    }
    setLoading(true)
    setPage(0)
    setAction(value)
  }

  function filterByUser(value: string) {
    setInputError('')
    setUserIdInput(value)
    if (value === userId) {
      return
    }
    setLoading(true)
    setPage(0)
    setUserId(value)
  }

  function handleUserSearch() {
    const value = userIdInput.trim()
    if (value !== '' && !/^\d+$/.test(value)) {
      setInputError('ID korisnika mora biti broj.')
      return
    }
    filterByUser(value)
  }

  function goToPage(newPage: number) {
    setLoading(true)
    setPage(newPage)
  }

  return (
    <div>
      <AdminMenu />
      <h1 className="text-2xl font-bold mb-1">Evidencija</h1>
      <p className="text-muted text-sm mb-5">
        Prijave, promene lozinki i izmene koje rade admini. Najnovije je prvo, a zapisi se čuvaju godinu dana.
      </p>

      <div className="flex flex-wrap items-center gap-3 mb-5 text-sm">
        <Dropdown
          label="Događaj:"
          value={action}
          onChange={handleActionFilter}
          options={[{ value: '', label: 'Svi događaji' }, ...actionOptions]}
        />
        <input
          type="search"
          inputMode="numeric"
          maxLength={19}
          placeholder="ID korisnika"
          value={userIdInput}
          onChange={(e) => setUserIdInput(e.target.value)}
          onKeyDown={(e) => {
            if (e.key === 'Enter') {
              handleUserSearch()
            }
          }}
          className="border border-line rounded px-3 py-1.5 w-36"
        />
        <button onClick={handleUserSearch} className="border border-ink rounded px-3 py-1.5 hover:bg-ink hover:text-white">
          Traži
        </button>
        {userId && (
          <button onClick={() => filterByUser('')} className="text-muted underline hover:text-ink">
            Svi korisnici
          </button>
        )}
      </div>

      {inputError && <p className="text-sm text-red-600 -mt-3 mb-4">{inputError}</p>}

      {loading && <p className="text-muted">Učitavanje...</p>}

      {!loading && error && <p className="text-red-600">{error}</p>}

      {!loading && !error && items.length === 0 && <p className="text-muted">Nema zapisa.</p>}

      {!loading && !error && items.length > 0 && (
        <div className="overflow-x-auto">
          <table className="w-full min-w-[800px] text-sm border border-line">
            <thead className="bg-surface text-left">
              <tr>
                <th className="p-2">Vreme</th>
                <th className="p-2">Događaj</th>
                <th className="p-2">Korisnik</th>
                <th className="p-2">Objekat</th>
                <th className="p-2">Promena</th>
                <th className="p-2">IP adresa</th>
              </tr>
            </thead>
            <tbody>
              {items.map((item) => (
                <tr key={item.id} className="border-t border-line align-top">
                  <td className="p-2 whitespace-nowrap">{formatDate(item.createdAt)}</td>
                  <td className="p-2">{actionLabel(item.action)}</td>
                  <td className="p-2">
                    {item.userId !== null ? (
                      <button
                        onClick={() => filterByUser(String(item.userId))}
                        title="Prikaži samo ovog korisnika"
                        className="underline hover:text-accent text-left"
                      >
                        {item.userEmail} (#{item.userId})
                      </button>
                    ) : (
                      <span className="text-muted">-</span>
                    )}
                  </td>
                  <td className="p-2">{item.entity || '-'}</td>
                  <td className="p-2 break-words">{changeText(item)}</td>
                  <td className="p-2 whitespace-nowrap">{item.ipAddress || '-'}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}

      {!loading && <Pagination page={page} totalPages={totalPages} onChange={goToPage} />}
    </div>
  )
}

export default AdminAuditLogPage
