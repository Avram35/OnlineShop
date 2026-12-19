import { useEffect, useState } from 'react'
import { createAttribute, updateAttribute } from '../api/admin'
import { getAttributes } from '../api/catalog'
import { ApiError } from '../api/client'
import type { AttributeGroup } from '../api/types'
import FormField from '../components/ui/FormField'
import AdminMenu from '../components/layout/AdminMenu'

function AdminAttributesPage() {
  const [groups, setGroups] = useState<AttributeGroup[]>([])
  const [loading, setLoading] = useState(true)
  const [editId, setEditId] = useState(0)
  const [name, setName] = useState('')
  const [value, setValue] = useState('')
  const [error, setError] = useState('')
  const [message, setMessage] = useState('')
  const [sending, setSending] = useState(false)

  useEffect(() => {
    getAttributes()
      .then((data) => {
        setGroups(data)
        setLoading(false)
      })
      .catch(() => {
        setError('Karakteristike ne mogu da se učitaju.')
        setLoading(false)
      })
  }, [])

  function startEdit(id: number, groupName: string, groupValue: string) {
    setEditId(id)
    setName(groupName)
    setValue(groupValue)
    setError('')
    setMessage('')
  }

  function cancelEdit() {
    setEditId(0)
    setName('')
    setValue('')
    setError('')
  }

  async function handleSubmit(e: React.FormEvent) {
    e.preventDefault()
    setMessage('')
    if (name.trim() === '' || value.trim() === '') {
      setError('Unesite naziv i vrednost.')
      return
    }

    setSending(true)
    try {
      if (editId) {
        await updateAttribute(editId, name.trim(), value.trim())
        setMessage('Karakteristika je izmenjena.')
      } else {
        await createAttribute(name.trim(), value.trim())
        setMessage('Karakteristika je dodata.')
      }
      const data = await getAttributes()
      setGroups(data)
      setEditId(0)
      setName('')
      setValue('')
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
      <h1 className="text-2xl font-bold mb-5">Karakteristike</h1>

      <form onSubmit={handleSubmit} className="border border-line rounded p-4 mb-6 flex flex-col gap-3 max-w-md">
        <h2 className="font-semibold">{editId ? 'Izmena karakteristike' : 'Nova karakteristika'}</h2>
        <FormField id="name" maxLength={60} label="Naziv (npr. RAM)" value={name} onChange={(e) => setName(e.target.value)} />
        <FormField id="value" maxLength={100} label="Vrednost (npr. 16 GB)" value={value} onChange={(e) => setValue(e.target.value)} />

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
        <div className="overflow-x-auto">
          <table className="w-full min-w-[600px] text-sm border border-line">
            <thead className="bg-surface text-left">
              <tr>
                <th className="p-2">ID</th>
                <th className="p-2">Naziv</th>
                <th className="p-2">Vrednost</th>
                <th className="p-2"></th>
              </tr>
            </thead>
            <tbody>
              {groups.map((group) =>
                group.values.map((v) => (
                  <tr key={v.id} className="border-t border-line">
                    <td className="p-2">{v.id}</td>
                    <td className="p-2">{group.name}</td>
                    <td className="p-2">{v.value}</td>
                    <td className="p-2 text-right">
                      <button onClick={() => startEdit(v.id, group.name, v.value)} className="underline">
                        Izmeni
                      </button>
                    </td>
                  </tr>
                )),
              )}
            </tbody>
          </table>
        </div>
      )}
    </div>
  )
}

export default AdminAttributesPage
