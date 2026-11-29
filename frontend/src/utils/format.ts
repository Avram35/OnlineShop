// 64990 -> "64.990 RSD"
const priceFormatter = new Intl.NumberFormat('sr-RS', { maximumFractionDigits: 0 })

export function formatPrice(amount: number) {
  return priceFormatter.format(amount) + ' RSD'
}
