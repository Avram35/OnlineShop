export function formatPrice(amount: number) {
  return amount.toLocaleString('sr-RS') + ' RSD'
}

export function formatDate(text: string) {
  const date = new Date(text)
  return date.toLocaleDateString('sr-RS') + ' ' + date.toLocaleTimeString('sr-RS', { hour: '2-digit', minute: '2-digit' })
}

export function formatStatus(status: string) {
  if (status === 'CREATED') return 'Čeka plaćanje'
  if (status === 'PROCESSING') return 'U obradi'
  if (status === 'SHIPPED') return 'Poslata'
  if (status === 'DELIVERED') return 'Isporučena'
  if (status === 'CANCELLED') return 'Otkazana'
  if (status === 'RETURNED') return 'Vraćena'
  return status
}

export function formatRole(role: string) {
  if (role === 'ADMIN') return 'Administrator'
  if (role === 'MODERATOR') return 'Moderator'
  return 'Kupac'
}

export function formatMonth(month: string) {
  const names = ['jan', 'feb', 'mar', 'apr', 'maj', 'jun', 'jul', 'avg', 'sep', 'okt', 'nov', 'dec']
  const parts = month.split('-')
  return names[Number(parts[1]) - 1] + ' ' + parts[0]
}

export function formatReturnStatus(status: string) {
  if (status === 'REQUESTED') return 'Na čekanju'
  if (status === 'APPROVED') return 'Odobren'
  if (status === 'RECEIVED') return 'Roba primljena'
  if (status === 'REJECTED') return 'Odbijen'
  return status
}

export function formatPaymentMethod(method: string | null) {
  if (method === 'CARD') return 'Kartica'
  if (method === 'CASH_ON_DELIVERY') return 'Pouzećem'
  return '-'
}
