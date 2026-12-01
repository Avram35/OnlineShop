import { useEffect, useState } from 'react'
import { createCategory, updateCategory } from '../api/admin'
import { getCategories } from '../api/catalog'
import { ApiError } from '../api/client'
import type { Category } from '../api/types'
import FormField from '../components/ui/FormField'
import AdminMenu from '../components/layout/AdminMenu'

interface CategoryRow {
  id: number
  name: string
  parentId: number | null
  parentName: string
}

function AdminCategoriesPage() {
  const [categories, setCategories] = useState<Category[]>([])
  const [loading, setLoading] = useState(true)
  const [editId, setEditId] = useState(0)
  const [name, setName] = useState('')
  const [parentId, setParentId] = useState('')
  const [error, setError] = useState('')
  const [message, setMessage] = useState('')
  const [sending, setSending] = useState(false)

  useEffect(() => {
    getCategories()
      .then((data) => {
        setCategories(data)
        setLoading(false)
      })
      .catch(() => {
        setError('Kategorije ne mogu da se učitaju.')
        setLoading(false)
      })
  }, [])

  const rows: CategoryRow[] = []
  for (const c of categories) {
    rows.push({ id: c.id, name: c.name, parentId: null, parentName: '' })
    for (const child of c.children) {
      rows.push({ id: child.id, name: child.name, parentId: c.id, parentName: c.name })
    }
  }

  function startEdit(row: CategoryRow) {
    setEditId(row.id)
    setName(row.name)
    setParentId(row.parentId ? String(row.parentId) : '')
    setError('')
    setMessage('')
  }

  function cancelEdit() {
    setEditId(0)
    setName('')
    setParentId('')
    setError('')
  }

  async function handleSubmit(e: React.FormEvent) {
    e.preventDefault()
    setMessage('')
    if (name.trim() === '') {
      setError('Unesite naziv.')
      return
    }

    let parent = null
    if (parentId !== '') {
      parent = Number(parentId)
    }

    setSending(true)
    try {
      if (editId) {
        await updateCategory(editId, name.trim(), parent)
        setMessage('Kategorija je izmenjena.')
      } else {
        await createCategory(name.trim(), parent)
        setMessage('Kategorija je dodata.')
      }
      const data = await getCategories()
      setCategories(data)
      setEditId(0)
      setName('')
      setParentId('')
      setError('')
    } catch (err) {
      if (err instanceof ApiError) {
        setError(err.message)
      } else {
        setError('Došlo je do greške.')
      }
    }
    setSending(false)
  }

  return (
    <div>
      <AdminMenu />
      <h1 className="text-2xl font-bold mb-5">Kategorije</h1>

      <form onSubmit={handleSubmit} className="border border-line rounded p-4 mb-6 flex flex-col gap-3 max-w-md">
        <h2 className="font-semibold">{editId ? 'Izmena kategorije' : 'Nova kategorija'}</h2>
        <FormField id="name" label="Naziv" value={name} onChange={(e) => setName(e.target.value)} />
        <div className="flex flex-col gap-1">
          <label htmlFor="parentId" className="text-sm font-medium">
            Nadkategorija
          </label>
          <select
            id="parentId"
            value={parentId}
            onChange={(e) => setParentId(e.target.value)}
            className="border border-line rounded px-3 py-2"
          >
            <option value="">Nema (glavna kategorija)</option>
            {categories.map((c) => {
              if (c.id === editId) {
                return null
              }
              return (
                <option key={c.id} value={c.id}>
                  {c.name}
                </option>
              )
            })}
          </select>
        </div>

        {error && <p className="text-sm text-red-600">{error}</p>}
        {message && <p className="text-sm text-green-700">{message}</p>}

        <div className="flex gap-3">
          <button
            type="submit"
            disabled={sending}
            className="bg-accent hover:bg-accent-dark text-white px-4 py-2 rounded text-sm disabled:opacity-60"
          >
            {editId ? 'Sačuvaj izmene' : 'Dodaj'}
          </button>
          {editId > 0 && (
            <button type="button" onClick={cancelEdit} className="text-sm text-muted underline">
              Odustani
            </button>
          )}
        </div>
      </form>

      {loading && <p className="text-muted">Učitavanje...</p>}

      {!loading && (
        <table className="w-full text-sm border border-line">
          <thead className="bg-surface text-left">
            <tr>
              <th className="p-2">ID</th>
              <th className="p-2">Naziv</th>
              <th className="p-2">Nadkategorija</th>
              <th className="p-2"></th>
            </tr>
          </thead>
          <tbody>
            {rows.map((row) => (
              <tr key={row.id} className="border-t border-line">
                <td className="p-2">{row.id}</td>
                <td className="p-2">{row.name}</td>
                <td className="p-2">{row.parentName}</td>
                <td className="p-2 text-right">
                  <button onClick={() => startEdit(row)} className="underline">
                    Izmeni
                  </button>
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      )}
    </div>
  )
}

export default AdminCategoriesPage
