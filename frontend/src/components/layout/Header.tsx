import { Link, NavLink } from 'react-router-dom'
import { useAuth } from '../../hooks/useAuth'
import { useCart } from '../../hooks/useCart'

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
      <div className="max-w-6xl mx-auto px-4 h-16 flex items-center justify-between gap-6">
        <Link to="/" className="text-xl font-bold">
          Online<span className="text-accent">Shop</span>
        </Link>

        <nav className="flex items-center gap-5 text-sm">
          <NavLink to="/katalog" className={getLinkClass}>
            Katalog
          </NavLink>

          {!loading && user && user.role === 'ADMIN' && (
            <NavLink to="/admin" className={getLinkClass}>
              Admin
            </NavLink>
          )}

          {!loading && user && (user.role === 'MODERATOR' || user.role === 'ADMIN') && (
            <NavLink to="/moderator" className={getLinkClass}>
              Porudžbine
            </NavLink>
          )}

          {!loading && user && (
            <>
              <NavLink to="/moje-porudzbine" className={getLinkClass}>
                Moje porudžbine
              </NavLink>
              <span className="text-muted">{user.firstName}</span>
              <button onClick={logout} className="text-muted hover:text-ink">
                Odjava
              </button>
            </>
          )}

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
