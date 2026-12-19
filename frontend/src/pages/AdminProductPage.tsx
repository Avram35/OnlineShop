import { useEffect, useState } from 'react'
import { Link, useNavigate, useParams } from 'react-router-dom'
import {
  createProduct,
  deleteProductImage,
  getAdminProduct,
  setStock,
  updateProduct,
  uploadProductImage,
} from '../api/admin'
import { getAttributes, getCategories } from '../api/catalog'
import { ApiError } from '../api/client'
import type { AttributeGroup, Category } from '../api/types'
import ConfirmDialog from '../components/ui/ConfirmDialog'
import type { ConfirmRequest } from '../components/ui/ConfirmDialog'
import FormField from '../components/ui/FormField'
import Dropdown from '../components/ui/Dropdown'

const IMAGE_TYPES = ['image/jpeg', 'image/png', 'image/webp']
const MAX_IMAGE_SIZE = 2 * 1024 * 1024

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
  const [uploading, setUploading] = useState(false)
  const [imageError, setImageError] = useState('')
  const [confirm, setConfirm] = useState<ConfirmRequest | null>(null)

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

  const categoryOptions = []
  for (const c of categories) {
    categoryOptions.push({ value: String(c.id), label: c.name, sub: false })
    for (const child of c.children) {
      categoryOptions.push({ value: String(child.id), label: child.name, sub: true })
    }
  }

  function toggleAttribute(attributeId: number) {
    if (attributeIds.includes(attributeId)) {
      setAttributeIds(attributeIds.filter((x) => x !== attributeId))
    } else {
      setAttributeIds([...attributeIds, attributeId])
    }
  }

  function showImageError(err: unknown) {
    if (err instanceof ApiError) {
      setImageError(err.fields.file || err.message)
    } else {
      setImageError('Slika nije sačuvana. Pokušajte ponovo.')
    }
  }

  async function handleImageChange(e: React.ChangeEvent<HTMLInputElement>) {
    const file = e.target.files ? e.target.files[0] : undefined
    e.target.value = ''
    if (!file) {
      return
    }
    if (!IMAGE_TYPES.includes(file.type)) {
      setImageError('Dozvoljene su samo JPG, PNG i WebP slike.')
      return
    }
    if (file.size > MAX_IMAGE_SIZE) {
      setImageError('Slika može imati najviše 2 MB.')
      return
    }

    setImageError('')
    setUploading(true)
    try {
      const product = await uploadProductImage(Number(id), file)
      setImageUrl(product.imageUrl || '')
    } catch (err) {
      showImageError(err)
    }
    setUploading(false)
  }

  function askDeleteImage() {
    setConfirm({
      title: 'Uklanjanje slike',
      message: 'Ukloniti sliku ovog proizvoda?',
      confirmText: 'Ukloni',
      danger: true,
      action: handleDeleteImage,
    })
  }

  async function handleDeleteImage() {
    setImageError('')
    setUploading(true)
    try {
      await deleteProductImage(Number(id))
      setImageUrl('')
    } catch (err) {
      showImageError(err)
    }
    setUploading(false)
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
      if (isNew) {
        navigate('/admin/proizvod/' + productId)
      } else {
        navigate('/admin')
      }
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
          maxLength={200}
          label="Naziv"
          value={name}
          onChange={(e) => setName(e.target.value)}
          error={fieldErrors.name}
        />

        <div className="flex flex-col gap-1">
          <p className="text-sm font-medium">Kategorija</p>
          <Dropdown
            full
            placeholder="Izaberite kategoriju"
            value={categoryId}
            onChange={setCategoryId}
            options={categoryOptions}
          />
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

        <div className="flex flex-col gap-2">
          <p className="text-sm font-medium">Slika</p>
          {isNew && <p className="text-sm text-muted">Sliku možete dodati kada sačuvate proizvod.</p>}
          {!isNew && (
            <div className="flex items-start gap-4">
              <div className="w-32 h-32 border border-line rounded bg-surface flex items-center justify-center overflow-hidden">
                {imageUrl ? (
                  <img src={imageUrl} alt={name} className="w-full h-full object-contain" />
                ) : (
                  <span className="text-xs text-muted">Nema slike</span>
                )}
              </div>
              <div className="flex flex-col gap-2 text-sm">
                <label className="border border-ink rounded px-3 py-1.5 text-center cursor-pointer hover:bg-ink hover:text-white">
                  {uploading ? 'Čuvanje...' : imageUrl ? 'Promeni sliku' : 'Izaberi sliku'}
                  <input
                    type="file"
                    accept="image/jpeg,image/png,image/webp"
                    onChange={handleImageChange}
                    disabled={uploading}
                    className="hidden"
                  />
                </label>
                {imageUrl && (
                  <button
                    type="button"
                    onClick={askDeleteImage}
                    disabled={uploading}
                    className="text-red-600 underline text-left"
                  >
                    Ukloni sliku
                  </button>
                )}
                <p className="text-xs text-muted">JPG, PNG ili WebP, najviše 2 MB.</p>
                {imageError && <p className="text-red-600">{imageError}</p>}
              </div>
            </div>
          )}
        </div>

        <div className="flex flex-col gap-1">
          <label htmlFor="description" className="text-sm font-medium">
            Opis
          </label>
          <textarea
            id="description"
            maxLength={5000}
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

      {confirm && <ConfirmDialog request={confirm} onClose={() => setConfirm(null)} />}
    </div>
  )
}

export default AdminProductPage
