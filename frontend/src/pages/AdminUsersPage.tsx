import { useEffect, useState } from 'react'
import { changeUserRole, getUsers, setUserActive } from '../api/admin'
import { ApiError } from '../api/client'
import type { AdminUser } from '../api/types'
import AdminMenu from '../components/layout/AdminMenu'
import ConfirmDialog from '../components/ui/ConfirmDialog'
import type { ConfirmRequest } from '../components/ui/ConfirmDialog'
import Dropdown from '../components/ui/Dropdown'
import Pagination from '../components/ui/Pagination'
import { useAuth } from '../hooks/useAuth'
import { formatRole } from '../utils/format'

const roleOptions = [
  { value: 'CUSTOMER', label: 'Kupac' },
  { value: 'MODERATOR', label: 'Moderator' },
  { value: 'ADMIN', label: 'Administrator' },
]

function AdminUsersPage() {
  const { user } = useAuth()
  const [users, setUsers] = useState<AdminUser[]>([])
  const [searchInput, setSearchInput] = useState('')
  const [search, setSearch] = useState('')
  const [role, setRole] = useState('')
  const [active, setActive] = useState('')
  const [page, setPage] = useState(0)
  const [totalPages, setTotalPages] = useState(0)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  const [actionError, setActionError] = useState('')
  const [confirm, setConfirm] = useState<ConfirmRequest | null>(null)

  useEffect(() => {
    getUsers(search, role, active, page)
      .then((data) => {
        setUsers(data.items)
        setTotalPages(data.totalPages)
        setError('')
        setLoading(false)
      })
      .catch(() => {
        setError('Korisnici trenutno ne mogu da se učitaju.')
        setLoading(false)
      })
  }, [search, role, active, page])

  function handleSearch() {
    if (searchInput.trim() === search) {
      return
    }
    setLoading(true)
    setPage(0)
    setSearch(searchInput.trim())
  }

  function handleRoleFilter(value: string) {
    if (value === role) {
      return
    }
    setLoading(true)
    setPage(0)
    setRole(value)
  }

  function handleActiveFilter(value: string) {
    if (value === active) {
      return
    }
    setLoading(true)
    setPage(0)
    setActive(value)
  }

  function goToPage(newPage: number) {
    setLoading(true)
    setPage(newPage)
  }

  function replaceUser(changed: AdminUser) {
    const newList = []
    for (const u of users) {
      if (u.id === changed.id) {
        newList.push(changed)
      } else {
        newList.push(u)
      }
    }
    setUsers(newList)
  }

  function showError(err: unknown) {
    if (err instanceof ApiError) {
      setActionError(err.message)
    } else {
      setActionError('Promena nije uspela. Pokušajte ponovo.')
    }
  }

  function askRoleChange(target: AdminUser, newRole: string) {
    if (newRole === target.role) {
      return
    }
    setConfirm({
      title: 'Promena uloge',
      message:
        'Promeniti ulogu za ' + target.firstName + ' ' + target.lastName + ' u ' + formatRole(newRole) + '?',
      confirmText: 'Promeni ulogu',
      action: () => changeRole(target, newRole),
    })
  }

  function askToggleActive(target: AdminUser) {
    if (target.active) {
      setConfirm({
        title: 'Blokiranje naloga',
        message: 'Blokirati nalog ' + target.email + '? Korisnik će odmah biti odjavljen.',
        confirmText: 'Blokiraj',
        danger: true,
        action: () => toggleActive(target),
      })
    } else {
      setConfirm({
        title: 'Aktiviranje naloga',
        message: 'Ponovo aktivirati nalog ' + target.email + '?',
        confirmText: 'Aktiviraj',
        action: () => toggleActive(target),
      })
    }
  }

  async function changeRole(target: AdminUser, newRole: string) {
    setActionError('')
    try {
      const data = await changeUserRole(target.id, newRole)
      replaceUser(data)
    } catch (err) {
      showError(err)
    }
  }

  async function toggleActive(target: AdminUser) {
    setActionError('')
    try {
      const data = await setUserActive(target.id, !target.active)
      replaceUser(data)
    } catch (err) {
      showError(err)
    }
  }

  return (
    <div>
      <AdminMenu />
      <h1 className="text-2xl font-bold mb-5">Korisnici</h1>

      <div className="flex flex-wrap items-center gap-3 mb-5 text-sm">
        <input
          type="search"
          maxLength={100}
          placeholder="Ime, prezime ili email"
          value={searchInput}
          onChange={(e) => setSearchInput(e.target.value)}
          onKeyDown={(e) => {
            if (e.key === 'Enter') {
              handleSearch()
            }
          }}
          className="border border-line rounded px-3 py-1.5 w-56"
        />
        <button onClick={handleSearch} className="border border-ink rounded px-3 py-1.5 hover:bg-ink hover:text-white">
          Traži
        </button>
        <Dropdown
          label="Uloga:"
          value={role}
          onChange={handleRoleFilter}
          options={[{ value: '', label: 'Sve uloge' }, ...roleOptions]}
        />
        <Dropdown
          value={active}
          onChange={handleActiveFilter}
          options={[
            { value: '', label: 'Svi nalozi' },
            { value: 'true', label: 'Samo aktivni' },
            { value: 'false', label: 'Samo blokirani' },
          ]}
        />
      </div>

      {actionError && <p className="text-red-600 mb-4">{actionError}</p>}

      {loading && <p className="text-muted">Učitavanje...</p>}

      {!loading && error && <p className="text-red-600">{error}</p>}

      {!loading && !error && users.length === 0 && <p className="text-muted">Nema korisnika.</p>}

      {!loading && users.length > 0 && (
        <div className="overflow-x-auto">
          <table className="w-full min-w-[600px] text-sm border border-line">
            <thead className="bg-surface text-left">
              <tr>
                <th className="p-2">Ime i prezime</th>
                <th className="p-2">Email</th>
                <th className="p-2">Uloga</th>
                <th className="p-2">Status</th>
                <th className="p-2"></th>
              </tr>
            </thead>
            <tbody>
              {users.map((u) => (
                <tr key={u.id} className="border-t border-line">
                  <td className="p-2">
                    {u.firstName} {u.lastName}
                    {user && user.id === u.id && <span className="text-muted ml-1">(vi)</span>}
                  </td>
                  <td className="p-2">{u.email}</td>
                  <td className="p-2">
                    <Dropdown value={u.role} onChange={(value) => askRoleChange(u, value)} options={roleOptions} />
                  </td>
                  <td className="p-2">
                    {u.active ? (
                      <span className="text-green-700">Aktivan</span>
                    ) : (
                      <span className="text-red-600">Blokiran</span>
                    )}
                  </td>
                  <td className="p-2 text-right">
                    <button onClick={() => askToggleActive(u)} className="text-muted underline hover:text-ink">
                      {u.active ? 'Blokiraj' : 'Aktiviraj'}
                    </button>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}

      {!loading && <Pagination page={page} totalPages={totalPages} onChange={goToPage} />}

      {confirm && <ConfirmDialog request={confirm} onClose={() => setConfirm(null)} />}
    </div>
  )
}

export default AdminUsersPage
