interface PaginationProps {
  page: number
  totalPages: number
  onChange: (page: number) => void
}

function Pagination({ page, totalPages, onChange }: PaginationProps) {
  if (totalPages <= 1) {
    return null
  }

  const numbers = []
  for (let i = 0; i < totalPages; i++) {
    numbers.push(i)
  }

  return (
    <div className="flex items-center justify-center gap-2 mt-6 text-sm">
      <button
        onClick={() => onChange(page - 1)}
        disabled={page === 0}
        className="border border-line rounded px-3 py-1.5 disabled:opacity-50"
      >
        Prethodna
      </button>
      {numbers.map((n) => (
        <button
          key={n}
          onClick={() => onChange(n)}
          className={
            n === page ? 'bg-ink text-white rounded px-3 py-1.5' : 'border border-line rounded px-3 py-1.5 hover:border-ink'
          }
        >
          {n + 1}
        </button>
      ))}
      <button
        onClick={() => onChange(page + 1)}
        disabled={page + 1 >= totalPages}
        className="border border-line rounded px-3 py-1.5 disabled:opacity-50"
      >
        Sledeća
      </button>
    </div>
  )
}

export default Pagination
