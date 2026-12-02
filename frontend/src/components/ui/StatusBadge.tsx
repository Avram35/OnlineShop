import { formatStatus } from '../../utils/format'

interface StatusBadgeProps {
  status: string
}

function StatusBadge({ status }: StatusBadgeProps) {
  let color = 'bg-gray-100 text-gray-700'
  if (status === 'CREATED') {
    color = 'bg-yellow-100 text-yellow-800'
  } else if (status === 'PROCESSING') {
    color = 'bg-blue-100 text-blue-800'
  } else if (status === 'SHIPPED') {
    color = 'bg-purple-100 text-purple-800'
  } else if (status === 'DELIVERED') {
    color = 'bg-green-100 text-green-800'
  } else if (status === 'CANCELLED') {
    color = 'bg-red-100 text-red-700'
  } else if (status === 'RETURNED') {
    color = 'bg-orange-100 text-orange-800'
  }

  return (
    <span className={'inline-block rounded-full px-2.5 py-0.5 text-xs font-medium whitespace-nowrap ' + color}>
      {formatStatus(status)}
    </span>
  )
}

export default StatusBadge
