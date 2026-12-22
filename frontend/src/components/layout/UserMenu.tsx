import { useEffect, useRef, useState } from 'react'
import { Link, useNavigate } from 'react-router-dom'
import type { User } from '../../api/types'

interface UserMenuProps {
  user: User
  onLogout: () => Promise<void>
}

function UserMenu({ user, onLogout }: UserMenuProps) {
  const [open, setOpen] = useState(false)
  const ref = useRef<HTMLDivElement>(null)
  const navigate = useNavigate()

  useEffect(() => {
    function handleClick(e: MouseEvent) {
      if (ref.current && !ref.current.contains(e.target as Node)) {
        setOpen(false)
      }
    }
    document.addEventListener('mousedown', handleClick)
    return () => {
      document.removeEventListener('mousedown', handleClick)
    }
  }, [])

  async function handleLogout() {
    setOpen(false)
    await onLogout()
    navigate('/')
  }

  let roleName = 'Kupac'
  if (user.role === 'ADMIN') {
    roleName = 'Administrator'
  } else if (user.role === 'MODERATOR') {
    roleName = 'Moderator'
  }

  return (
    <div ref={ref} className="relative">
      <button
        type="button"
        onClick={() => setOpen(!open)}
        className="flex items-center gap-2 border border-line rounded-full pl-1 pr-3 py-1 hover:border-ink"
      >
        <span className="w-7 h-7 rounded-full bg-accent text-white flex items-center justify-center font-semibold">
          {user.firstName.charAt(0).toUpperCase()}
        </span>
        <span className="font-medium text-ink">{user.firstName}</span>
        <svg width="12" height="12" viewBox="0 0 12 12" className={open ? 'rotate-180' : ''}>
          <path d="M2 4l4 4 4-4" fill="none" stroke="currentColor" strokeWidth="1.5" />
        </svg>
      </button>

      {open && (
        <div className="absolute right-0 mt-2 w-60 bg-white border border-line rounded-lg shadow-lg z-20">
          <div className="px-4 py-3 border-b border-line">
            <p className="font-medium text-ink">
              {user.firstName} {user.lastName}
            </p>
            <p className="text-muted text-xs">{user.email}</p>
            <p className="text-xs text-accent mt-1">{roleName}</p>
          </div>
          <Link
            to="/moje-porudzbine"
            onClick={() => setOpen(false)}
            className="block px-4 py-2 text-ink hover:bg-surface"
          >
            Moje porudžbine
          </Link>
          <Link
            to="/promena-lozinke"
            onClick={() => setOpen(false)}
            className="block px-4 py-2 text-ink hover:bg-surface"
          >
            Promena lozinke
          </Link>
          {user.role === 'CUSTOMER' && (
            <Link
              to="/brisanje-naloga"
              onClick={() => setOpen(false)}
              className="block px-4 py-2 text-ink hover:bg-surface"
            >
              Brisanje naloga
            </Link>
          )}
          {user.role === 'ADMIN' && (
            <Link
              to="/admin/2fa"
              onClick={() => setOpen(false)}
              className="block px-4 py-2 text-ink hover:bg-surface"
            >
              Dvofaktorska prijava
            </Link>
          )}
          <button
            type="button"
            onClick={handleLogout}
            className="w-full text-left px-4 py-2 text-red-600 hover:bg-surface border-t border-line"
          >
            Odjava
          </button>
        </div>
      )}
    </div>
  )
}

export default UserMenu
