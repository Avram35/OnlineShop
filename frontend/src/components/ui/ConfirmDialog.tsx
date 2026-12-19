import { useEffect } from 'react'

export interface ConfirmRequest {
  title: string
  message: string
  confirmText: string
  danger?: boolean
  action: () => void
}

interface ConfirmDialogProps {
  request: ConfirmRequest
  onClose: () => void
}

function ConfirmDialog({ request, onClose }: ConfirmDialogProps) {
  useEffect(() => {
    function handleKey(e: KeyboardEvent) {
      if (e.key === 'Escape') {
        onClose()
      }
    }
    document.addEventListener('keydown', handleKey)
    return () => {
      document.removeEventListener('keydown', handleKey)
    }
  }, [onClose])

  function handleConfirm() {
    onClose()
    request.action()
  }

  let confirmClass = 'bg-accent hover:bg-accent-dark text-white rounded px-4 py-2'
  if (request.danger) {
    confirmClass = 'bg-red-600 hover:bg-red-700 text-white rounded px-4 py-2'
  }

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/40 px-4" onClick={onClose}>
      <div className="bg-white rounded-lg shadow-xl w-full max-w-sm p-6" onClick={(e) => e.stopPropagation()}>
        <h2 className="text-lg font-semibold">{request.title}</h2>
        <p className="text-sm text-muted mt-2">{request.message}</p>
        <div className="flex justify-end gap-2 mt-6 text-sm">
          <button type="button" onClick={onClose} className="border border-line rounded px-4 py-2 hover:border-ink">
            Odustani
          </button>
          <button type="button" onClick={handleConfirm} className={confirmClass}>
            {request.confirmText}
          </button>
        </div>
      </div>
    </div>
  )
}

export default ConfirmDialog
