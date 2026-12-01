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
