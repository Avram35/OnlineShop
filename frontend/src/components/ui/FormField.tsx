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
  let inputClass = 'border rounded px-3 py-2 outline-none focus:border-ink'
  if (error) {
    inputClass += ' border-red-500'
  } else {
    inputClass += ' border-line'
  }

  return (
    <div className="flex flex-col gap-1">
      <label htmlFor={id} className="text-sm font-medium">
        {label}
      </label>
      <input
        id={id}
        name={id}
        type={type}
        value={value}
        onChange={onChange}
        autoComplete={autoComplete}
        maxLength={maxLength}
        className={inputClass}
      />
      {error && <p className="text-sm text-red-600">{error}</p>}
    </div>
  )
}

export default FormField
