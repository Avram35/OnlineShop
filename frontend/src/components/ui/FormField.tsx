import { useState } from 'react'

interface FormFieldProps {
  id: string
  label: string
  type?: string
  value: string
  onChange: (e: React.ChangeEvent<HTMLInputElement>) => void
  error?: string
  autoComplete?: string
  maxLength?: number
}

function FormField({ id, label, type = 'text', value, onChange, error, autoComplete, maxLength }: FormFieldProps) {
  const [showPassword, setShowPassword] = useState(false)
  const isPassword = type === 'password'

  let inputClass = 'w-full border rounded px-3 py-2 outline-none focus:border-ink'
  if (error) {
    inputClass += ' border-red-500'
  } else {
    inputClass += ' border-line'
  }
  if (isPassword) {
    inputClass += ' pr-10'
  }

  let inputType = type
  if (isPassword && showPassword) {
    inputType = 'text'
  }

  return (
    <div className="flex flex-col gap-1">
      <label htmlFor={id} className="text-sm font-medium">
        {label}
      </label>
      <div className="relative">
        <input
          id={id}
          name={id}
          type={inputType}
          value={value}
          onChange={onChange}
          autoComplete={autoComplete}
          maxLength={maxLength}
          className={inputClass}
        />
        {isPassword && (
          <button
            type="button"
            onClick={() => setShowPassword(!showPassword)}
            aria-label={showPassword ? 'Sakrij lozinku' : 'Prikaži lozinku'}
            title={showPassword ? 'Sakrij lozinku' : 'Prikaži lozinku'}
            className="absolute inset-y-0 right-0 px-3 flex items-center text-muted hover:text-ink"
          >
            <svg
              width="20"
              height="20"
              viewBox="0 0 24 24"
              fill="none"
              stroke="currentColor"
              strokeWidth="2"
              strokeLinecap="round"
              strokeLinejoin="round"
              aria-hidden="true"
            >
              <path d="M2 12s3.5-7 10-7 10 7 10 7-3.5 7-10 7S2 12 2 12z" />
              <circle cx="12" cy="12" r="3" />
              {showPassword && <line x1="3" y1="3" x2="21" y2="21" />}
            </svg>
          </button>
        )}
      </div>
      {error && <p className="text-sm text-red-600">{error}</p>}
    </div>
  )
}

export default FormField
