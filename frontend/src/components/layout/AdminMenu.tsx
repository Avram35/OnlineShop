import { NavLink } from 'react-router-dom'

function getLinkClass({ isActive }: { isActive: boolean }) {
  if (isActive) {
    return 'border-b-2 border-accent pb-2 font-medium'
  }
  return 'pb-2 text-muted hover:text-ink'
}

function AdminMenu() {
  return (
    <div className="flex gap-4 sm:gap-6 overflow-x-auto whitespace-nowrap border-b border-line mb-6 text-sm">
      <NavLink to="/admin" end className={getLinkClass}>
        Proizvodi
      </NavLink>
      <NavLink to="/admin/kategorije" className={getLinkClass}>
        Kategorije
      </NavLink>
      <NavLink to="/admin/karakteristike" className={getLinkClass}>
        Karakteristike
      </NavLink>
      <NavLink to="/admin/korisnici" className={getLinkClass}>
        Korisnici
      </NavLink>
      <NavLink to="/admin/izvestaji" className={getLinkClass}>
        Izveštaji
      </NavLink>
      <NavLink to="/admin/evidencija" className={getLinkClass}>
        Evidencija
      </NavLink>
      <NavLink to="/admin/2fa" className={getLinkClass}>
        Dvofaktorska prijava
      </NavLink>
    </div>
  )
}

export default AdminMenu
