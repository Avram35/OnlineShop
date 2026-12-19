import { NavLink } from 'react-router-dom'

function getLinkClass({ isActive }: { isActive: boolean }) {
  if (isActive) {
    return 'border-b-2 border-accent pb-2 font-medium'
  }
  return 'pb-2 text-muted hover:text-ink'
}

function ModeratorMenu() {
  return (
    <div className="flex gap-4 sm:gap-6 overflow-x-auto whitespace-nowrap border-b border-line mb-6 text-sm">
      <NavLink to="/moderator" end className={getLinkClass}>
        Porudžbine
      </NavLink>
      <NavLink to="/moderator/povracaji" className={getLinkClass}>
        Povraćaji
      </NavLink>
    </div>
  )
}

export default ModeratorMenu
