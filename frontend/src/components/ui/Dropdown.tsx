import { useEffect, useRef, useState } from 'react'

interface Option {
  value: string
  label: string
  sub?: boolean
}

interface DropdownProps {
  label?: string
  placeholder?: string
  value: string
  options: Option[]
  onChange: (value: string) => void
  full?: boolean
  error?: boolean
}

function Dropdown({ label, placeholder, value, options, onChange, full, error }: DropdownProps) {
  const [open, setOpen] = useState(false)
  const ref = useRef<HTMLDivElement>(null)

  let selectedLabel = placeholder || ''
  for (const o of options) {
    if (o.value === value) {
      selectedLabel = o.label
    }
  }

  useEffect(() => {
    function handleClick(e: MouseEvent) {
      if (ref.current && !ref.current.contains(e.target as Node)) {
        setOpen(false)
      }
    }
    function handleKey(e: KeyboardEvent) {
      if (e.key === 'Escape') {
        setOpen(false)
      }
    }

    document.addEventListener('mousedown', handleClick)
    document.addEventListener('keydown', handleKey)
    return () => {
      document.removeEventListener('mousedown', handleClick)
      document.removeEventListener('keydown', handleKey)
    }
  }, [])

  let buttonClass = 'flex items-center gap-2 border rounded bg-white hover:border-ink'
  if (error) {
    buttonClass += ' border-red-500'
  } else {
    buttonClass += ' border-line'
  }
  let listClass = 'absolute mt-1 bg-white border border-line rounded-lg shadow-lg py-1 z-10 max-h-72 overflow-y-auto'
  if (full) {
    buttonClass += ' w-full justify-between px-3 py-2 text-base'
    listClass += ' left-0 w-full'
  } else {
    buttonClass += ' px-3 py-1.5'
    listClass += ' right-0 w-52'
  }

  let selectedClass = 'font-medium'
  if (value === '' && placeholder) {
    selectedClass = 'text-muted'
  }

  return (
    <div ref={ref} className="relative text-sm">
      <button type="button" onClick={() => setOpen(!open)} className={buttonClass}>
        {label && <span className="text-muted">{label}</span>}
        <span className={selectedClass}>{selectedLabel}</span>
        <svg width="12" height="12" viewBox="0 0 12 12" className={open ? 'rotate-180' : ''}>
          <path d="M2 4l4 4 4-4" fill="none" stroke="currentColor" strokeWidth="1.5" />
        </svg>
      </button>

      {open && (
        <ul className={listClass}>
          {options.map((o) => (
            <li key={o.value}>
              <button
                type="button"
                onClick={() => {
                  onChange(o.value)
                  setOpen(false)
                }}
                className={
                  'w-full text-left py-2 pr-3 hover:bg-surface flex justify-between ' +
                  (o.sub ? 'pl-7 ' : 'pl-3 ') +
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
