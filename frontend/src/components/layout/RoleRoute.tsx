import { Navigate, Outlet, useLocation } from 'react-router-dom'
import type { Role } from '../../api/types'
import { useAuth } from '../../hooks/useAuth'

function RoleRoute({ roles }: { roles: Role[] }) {
  const { user, loading } = useAuth()
  const location = useLocation()

  if (loading) {
    return <p className="text-muted">Učitavanje...</p>
  }

  if (!user) {
    return <Navigate to="/prijava" state={{ from: location.pathname }} replace />
  }

  if (!roles.includes(user.role)) {
    return (
      <div className="text-center py-16">
        <h1 className="text-2xl font-bold">Nemate pristup</h1>
        <p className="text-muted mt-2">Ova stranica nije dostupna za vaš nalog.</p>
      </div>
    )
  }

  return <Outlet />
}

export default RoleRoute
