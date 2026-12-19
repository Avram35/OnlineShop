import { Link, NavLink } from 'react-router-dom'
import { useAuth } from '../../hooks/useAuth'
import { useCart } from '../../hooks/useCart'
import UserMenu from './UserMenu'

function getLinkClass({ isActive }: { isActive: boolean }) {
  if (isActive) {
    return 'text-ink underline underline-offset-4'
  }
  return 'text-muted hover:text-ink'
}

function Header() {
  const { user, loading, logout } = useAuth()
  const { count } = useCart()

  return (
    <header className="border-b border-line">
      <div className="max-w-6xl mx-auto px-4 py-3 sm:py-0 sm:h-16 flex flex-wrap items-center justify-between gap-3 sm:gap-6">
        <Link to="/" className="text-xl font-bold">
          Online<span className="text-accent">Shop</span>
        </Link>

        <nav className="flex flex-wrap items-center gap-3 sm:gap-5 text-sm">
          <NavLink to="/katalog" className={getLinkClass}>
            Katalog
          </NavLink>

          {!loading && user && user.role === 'ADMIN' && (
            <NavLink to="/admin" className={getLinkClass}>
              Administracija
            </NavLink>
          )}

          {!loading && user && (user.role === 'MODERATOR' || user.role === 'ADMIN') && (
            <NavLink to="/moderator" className={getLinkClass}>
              Obrada porudžbina
            </NavLink>
          )}

          <span className="hidden sm:block h-6 border-l border-line"></span>

          {!loading && user && <UserMenu user={user} onLogout={logout} />}

          {!loading && !user && (
            <NavLink to="/prijava" className={getLinkClass}>
              Prijava
            </NavLink>
          )}

          <NavLink to="/korpa" className="bg-ink text-white px-3 py-1.5 rounded hover:bg-black">
            Korpa ({count})
          </NavLink>
        </nav>
      </div>
    </header>
  )
}

export default Header
