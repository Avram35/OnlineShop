import { useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import { ApiError } from '../api/client'
import { approveReturn, getReturns, receiveReturn, rejectReturn } from '../api/moderator'
import type { ReturnItem } from '../api/types'
import ModeratorMenu from '../components/layout/ModeratorMenu'
import ConfirmDialog from '../components/ui/ConfirmDialog'
import type { ConfirmRequest } from '../components/ui/ConfirmDialog'
import Dropdown from '../components/ui/Dropdown'
import Pagination from '../components/ui/Pagination'
import ReturnBadge from '../components/ui/ReturnBadge'
import { useAuth } from '../hooks/useAuth'
import { formatDate, formatPrice } from '../utils/format'

function ModeratorReturnsPage() {
  const { user } = useAuth()
  const [returns, setReturns] = useState<ReturnItem[]>([])
  const [status, setStatus] = useState('REQUESTED')
  const [page, setPage] = useState(0)
  const [totalPages, setTotalPages] = useState(0)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  const [actionError, setActionError] = useState('')
  const [confirm, setConfirm] = useState<ConfirmRequest | null>(null)

  useEffect(() => {
    getReturns(status, page)
      .then((data) => {
        setReturns(data.items)
        setTotalPages(data.totalPages)
        setError('')
        setLoading(false)
      })
      .catch(() => {
        setError('Zahtevi za povraćaj trenutno ne mogu da se učitaju.')
        setLoading(false)
      })
  }, [status, page])

  function handleStatusChange(value: string) {
    if (value === status) {
      return
    }
    setLoading(true)
    setPage(0)
    setStatus(value)
  }

  function goToPage(newPage: number) {
    setLoading(true)
    setPage(newPage)
  }

  function askApprove(item: ReturnItem) {
    setConfirm({
      title: 'Odobravanje povraćaja',
      message:
        'Odobriti povraćaj za porudžbinu ' +
        item.orderNumber +
        '? Kupac zatim šalje robu, a novac se vraća kada roba stigne.',
      confirmText: 'Odobri',
      action: () => decide(item, 'approve'),
    })
  }

  function askReject(item: ReturnItem) {
    setConfirm({
      title: 'Odbijanje povraćaja',
      message: 'Odbiti povraćaj za porudžbinu ' + item.orderNumber + '?',
      confirmText: 'Odbij',
      danger: true,
      action: () => decide(item, 'reject'),
    })
  }

  function askReceive(item: ReturnItem) {
    setConfirm({
      title: 'Prijem robe',
      message:
        'Da li je roba za porudžbinu ' +
        item.orderNumber +
        ' stigla? Biće vraćena na zalihu, a kupcu će biti vraćen novac.',
      confirmText: 'Roba primljena',
      action: () => decide(item, 'receive'),
    })
  }

  async function decide(item: ReturnItem, action: string) {
    setActionError('')
    try {
      let data
      if (action === 'approve') {
        data = await approveReturn(item.id)
      } else if (action === 'reject') {
        data = await rejectReturn(item.id)
      } else {
        data = await receiveReturn(item.id)
      }
      const newList = []
      for (const r of returns) {
        if (r.id === data.id) {
          newList.push(data)
        } else {
          newList.push(r)
        }
      }
      setReturns(newList)
    } catch (err) {
      if (err instanceof ApiError) {
        setActionError(err.message)
      } else {
        setActionError('Došlo je do greške. Pokušajte ponovo.')
      }
    }
  }

  const canEdit = user !== null && user.role === 'MODERATOR'

  return (
    <div>
      <ModeratorMenu />
      <div className="flex flex-wrap items-center justify-between gap-3 mb-5">
        <h1 className="text-2xl font-bold">Zahtevi za povraćaj</h1>
        <Dropdown
          label="Status:"
          value={status}
          onChange={handleStatusChange}
          options={[
            { value: '', label: 'Svi zahtevi' },
            { value: 'REQUESTED', label: 'Na čekanju' },
            { value: 'APPROVED', label: 'Čeka robu' },
            { value: 'RECEIVED', label: 'Roba primljena' },
            { value: 'REJECTED', label: 'Odbijeni' },
          ]}
        />
      </div>

      {actionError && <p className="text-red-600 mb-4">{actionError}</p>}

      {loading && <p className="text-muted">Učitavanje...</p>}

      {!loading && error && <p className="text-red-600">{error}</p>}

      {!loading && !error && returns.length === 0 && <p className="text-muted">Nema zahteva za povraćaj.</p>}

      {!loading && returns.length > 0 && (
        <div className="border border-line rounded-lg overflow-x-auto">
          <table className="w-full min-w-[600px] text-sm">
            <thead className="bg-surface text-left text-muted">
              <tr>
                <th className="px-4 py-3 font-medium">Porudžbina</th>
                <th className="px-4 py-3 font-medium">Razlog</th>
                <th className="px-4 py-3 font-medium">Zatraženo</th>
                <th className="px-4 py-3 font-medium">Status</th>
                <th className="px-4 py-3 font-medium text-right">Vraćeno</th>
                <th className="px-4 py-3"></th>
              </tr>
            </thead>
            <tbody>
              {returns.map((item) => (
                <tr key={item.id} className="border-t border-line align-top">
                  <td className="px-4 py-3">
                    <Link to={'/moderator/porudzbina/' + item.orderId} className="font-medium hover:text-accent">
                      {item.orderNumber}
                    </Link>
                  </td>
                  <td className="px-4 py-3 max-w-xs">{item.reason}</td>
                  <td className="px-4 py-3 text-muted whitespace-nowrap">{formatDate(item.requestedAt)}</td>
                  <td className="px-4 py-3">
                    <ReturnBadge status={item.status} />
                  </td>
                  <td className="px-4 py-3 text-right whitespace-nowrap">
                    {item.status === 'RECEIVED' ? formatPrice(item.refunded) : '-'}
                  </td>
                  <td className="px-4 py-3 text-right whitespace-nowrap">
                    {canEdit && item.status === 'REQUESTED' && (
                      <>
                        <button
                          onClick={() => askApprove(item)}
                          className="bg-accent hover:bg-accent-dark text-white rounded px-3 py-1 mr-2"
                        >
                          Odobri
                        </button>
                        <button
                          onClick={() => askReject(item)}
                          className="border border-line rounded px-3 py-1 hover:border-ink"
                        >
                          Odbij
                        </button>
                      </>
                    )}
                    {canEdit && item.status === 'APPROVED' && (
                      <button
                        onClick={() => askReceive(item)}
                        className="bg-accent hover:bg-accent-dark text-white rounded px-3 py-1"
                      >
                        Roba primljena
                      </button>
                    )}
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

export default ModeratorReturnsPage
