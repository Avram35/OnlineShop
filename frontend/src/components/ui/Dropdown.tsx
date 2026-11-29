import { useEffect, useRef, useState } from 'react'

interface Option {
  value: string
  label: string
}

interface DropdownProps {
  label?: string // tekst ispred izabrane vrednosti, npr. "Sortiraj:"
  value: string
  options: Option[]
  onChange: (value: string) => void
}

// Nas padajuci meni umesto <select>, jer se lista od <select>-a ne moze stilizovati.
function Dropdown({ label, value, options, onChange }: DropdownProps) {
  const [open, setOpen] = useState(false)
  const ref = useRef<HTMLDivElement>(null)

  const selected = options.find((o) => o.value === value)

  // zatvori kad se klikne bilo gde van menija ili pritisne Escape
  useEffect(() => {
    if (!open) return

    function handleClick(e: MouseEvent) {
      if (ref.current && !ref.current.contains(e.target as Node)) {
        setOpen(false)
      }
    }
    function handleKey(e: KeyboardEvent) {
      if (e.key === 'Escape') setOpen(false)
    }

    document.addEventListener('mousedown', handleClick)
    document.addEventListener('keydown', handleKey)
    return () => {
      document.removeEventListener('mousedown', handleClick)
      document.removeEventListener('keydown', handleKey)
    }
  }, [open])

  return (
    <div ref={ref} className="relative text-sm">
      <button
        type="button"
        onClick={() => setOpen(!open)}
        className="flex items-center gap-2 border border-line rounded px-3 py-1.5 bg-white hover:border-ink"
      >
        {label && <span className="text-muted">{label}</span>}
        <span className="font-medium">{selected?.label}</span>
        <svg
          width="12"
          height="12"
          viewBox="0 0 12 12"
          className={'transition-transform ' + (open ? 'rotate-180' : '')}
        >
          <path d="M2 4l4 4 4-4" fill="none" stroke="currentColor" strokeWidth="1.5" />
        </svg>
      </button>

      {open && (
        <ul className="absolute right-0 mt-1 w-52 bg-white border border-line rounded-lg shadow-lg py-1 z-10">
          {options.map((o) => (
            <li key={o.value}>
              <button
                type="button"
                onClick={() => {
                  onChange(o.value)
                  setOpen(false)
                }}
                className={
                  'w-full text-left px-3 py-2 hover:bg-surface flex justify-between ' +
                  (o.value === value ? 'font-semibold' : '')
                }
              >
                {o.label}
                {o.value === value && <span className="text-accent">✓</span>}
              </button>
            </li>
          ))}
        </ul>
      )}
    </div>
  )
}

export default Dropdown
