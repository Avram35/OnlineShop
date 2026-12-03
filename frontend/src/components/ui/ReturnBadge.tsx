import { formatReturnStatus } from '../../utils/format'

interface ReturnBadgeProps {
  status: string
}

function ReturnBadge({ status }: ReturnBadgeProps) {
  let color = 'bg-yellow-100 text-yellow-800'
  if (status === 'APPROVED') {
    color = 'bg-blue-100 text-blue-800'
  } else if (status === 'RECEIVED') {
    color = 'bg-green-100 text-green-800'
  } else if (status === 'REJECTED') {
    color = 'bg-red-100 text-red-700'
  }

  return (
    <span className={'inline-block rounded-full px-2.5 py-0.5 text-xs font-medium whitespace-nowrap ' + color}>
      {formatReturnStatus(status)}
    </span>
  )
}

export default ReturnBadge
