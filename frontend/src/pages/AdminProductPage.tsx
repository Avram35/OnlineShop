import { useEffect, useState } from 'react'
import { Link, useNavigate, useParams } from 'react-router-dom'
import { createProduct, getAdminProduct, setStock, updateProduct } from '../api/admin'
import { getAttributes, getCategories } from '../api/catalog'
import { ApiError } from '../api/client'
import type { AttributeGroup, Category } from '../api/types'
import FormField from '../components/ui/FormField'

function AdminProductPage() {
  const { id } = useParams()
  const navigate = useNavigate()
  const isNew = id === undefined

  const [categories, setCategories] = useState<Category[]>([])
  const [attributes, setAttributes] = useState<AttributeGroup[]>([])

  const [name, setName] = useState('')
  const [categoryId, setCategoryId] = useState('')
  const [price, setPrice] = useState('')
  const [vatRate, setVatRate] = useState('20')
  const [imageUrl, setImageUrl] = useState('')
  const [description, setDescription] = useState('')
  const [quantity, setQuantity] = useState('0')
  const [attributeIds, setAttributeIds] = useState<number[]>([])

  const [loading, setLoading] = useState(!isNew)
  const [sending, setSending] = useState(false)
  const [error, setError] = useState('')
  const [fieldErrors, setFieldErrors] = useState<Record<string, string>>({})

  useEffect(() => {
    getCategories()
      .then((data) => setCategories(data))
      .catch(() => setCategories([]))
    getAttributes()
      .then((data) => setAttributes(data))
      .catch(() => setAttributes([]))
  }, [])

  useEffect(() => {
    if (id === undefined) {
      return
    }
    getAdminProduct(Number(id))
      .then((product) => {
        setName(product.name)
        setCategoryId(String(product.categoryId))
        setPrice(String(product.price))
        setVatRate(String(product.vatRate))
        setImageUrl(product.imageUrl || '')
        setDescription(product.description || '')
        setQuantity(String(product.quantity))
        const ids = []
        for (const a of product.attributes) {
          ids.push(a.id)
        }
        setAttributeIds(ids)
        setLoading(false)
      })
      .catch(() => {
        setError('Proizvod ne može da se učita.')
        setLoading(false)
      })
  }, [id])

  function toggleAttribute(attributeId: number) {
    if (attributeIds.includes(attributeId)) {
      setAttributeIds(attributeIds.filter((x) => x !== attributeId))
    } else {
      setAttributeIds([...attributeIds, attributeId])
    }
  }

  async function handleSubmit(e: React.FormEvent) {
    e.preventDefault()
    setError('')

    const errors: Record<string, string> = {}
    if (name.trim() === '') {
      errors.name = 'Unesite naziv.'
    }
    if (categoryId === '') {
      errors.categoryId = 'Izaberite kategoriju.'
    }
    if (price === '' || Number(price) < 0) {
      errors.price = 'Unesite ispravnu cenu.'
    }
    if (quantity === '' || Number(quantity) < 0) {
      errors.quantity = 'Unesite ispravnu količinu.'
    }
    setFieldErrors(errors)
    if (Object.keys(errors).length > 0) {
      return
    }

    const data = {
      categoryId: Number(categoryId),
      name: name.trim(),
      description: description.trim(),
      price: Number(price),
      vatRate: Number(vatRate),
      imageUrl: imageUrl.trim() === '' ? null : imageUrl.trim(),
      attributeIds: attributeIds,
    }

    setSending(true)
    try {
      let productId = Number(id)
      if (isNew) {
        const created = await createProduct(data)
        productId = created.id
      } else {
        await updateProduct(productId, data)
      }
      await setStock(productId, Number(quantity))
      navigate('/admin')
    } catch (err) {
      if (err instanceof ApiError) {
        setError(err.message)
        setFieldErrors(err.fields)
      } else {
        setError('Došlo je do greške.')
      }
    }
    setSending(false)
  }

  if (loading) {
    return <p className="text-muted">Učitavanje...</p>
  }

  return (
    <div className="max-w-2xl">
      <Link to="/admin" className="text-sm text-muted underline hover:text-ink">
        Nazad na proizvode
      </Link>
      <h1 className="text-2xl font-bold mt-2 mb-6">{isNew ? 'Novi proizvod' : 'Izmena proizvoda'}</h1>

      {error && <p className="text-red-600 mb-4">{error}</p>}

      <form onSubmit={handleSubmit} className="flex flex-col gap-4">
        <FormField
          id="name"
          label="Naziv"
          value={name}
          onChange={(e) => setName(e.target.value)}
          error={fieldErrors.name}
        />

        <div className="flex flex-col gap-1">
          <label htmlFor="categoryId" className="text-sm font-medium">
            Kategorija
          </label>
          <select
            id="categoryId"
            value={categoryId}
            onChange={(e) => setCategoryId(e.target.value)}
            className="border border-line rounded px-3 py-2"
          >
            <option value="">Izaberite kategoriju</option>
            {categories.map((c) => (
              <optgroup key={c.id} label={c.name}>
                <option value={c.id}>{c.name}</option>
                {c.children.map((child) => (
                  <option key={child.id} value={child.id}>
                    {child.name}
                  </option>
                ))}
              </optgroup>
            ))}
          </select>
          {fieldErrors.categoryId && <p className="text-sm text-red-600">{fieldErrors.categoryId}</p>}
        </div>

        <div className="grid grid-cols-3 gap-4">
          <FormField
            id="price"
            label="Cena sa PDV-om (RSD)"
            type="number"
            value={price}
            onChange={(e) => setPrice(e.target.value)}
            error={fieldErrors.price}
          />
          <FormField
            id="vatRate"
            label="PDV (%)"
            type="number"
            value={vatRate}
            onChange={(e) => setVatRate(e.target.value)}
            error={fieldErrors.vatRate}
          />
          <FormField
            id="quantity"
            label="Količina u magacinu"
            type="number"
            value={quantity}
            onChange={(e) => setQuantity(e.target.value)}
            error={fieldErrors.quantity}
          />
        </div>

        <FormField
          id="imageUrl"
          label="Adresa slike"
          value={imageUrl}
          onChange={(e) => setImageUrl(e.target.value)}
          error={fieldErrors.imageUrl}
        />

        <div className="flex flex-col gap-1">
          <label htmlFor="description" className="text-sm font-medium">
            Opis
          </label>
          <textarea
            id="description"
            rows={4}
            value={description}
            onChange={(e) => setDescription(e.target.value)}
            className="border border-line rounded px-3 py-2"
          />
          {fieldErrors.description && <p className="text-sm text-red-600">{fieldErrors.description}</p>}
        </div>

        <div>
          <p className="text-sm font-medium mb-2">Karakteristike</p>
          <div className="grid grid-cols-2 gap-4 text-sm">
            {attributes.map((group) => (
              <div key={group.name}>
                <p className="font-semibold mb-1">{group.name}</p>
                {group.values.map((v) => (
                  <label key={v.id} className="flex items-center gap-2 cursor-pointer">
                    <input
                      type="checkbox"
                      checked={attributeIds.includes(v.id)}
                      onChange={() => toggleAttribute(v.id)}
                    />
                    {v.value}
                  </label>
                ))}
              </div>
            ))}
          </div>
        </div>

        <button
          type="submit"
          disabled={sending}
          className="bg-accent hover:bg-accent-dark text-white py-2 rounded disabled:opacity-60"
        >
          {sending ? 'Čuvanje...' : 'Sačuvaj'}
        </button>
      </form>
    </div>
  )
}

export default AdminProductPage
