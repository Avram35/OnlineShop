import { api } from './client'
import type { ModeratorOrder, ModeratorOrderItem, ReturnItem } from './types'

export interface ModeratorOrderList {
  items: ModeratorOrderItem[]
  page: number
  size: number
  totalItems: number
  totalPages: number
}

export interface ReturnList {
  items: ReturnItem[]
  page: number
  size: number
  totalItems: number
  totalPages: number
}

export async function getModeratorOrders(status: string, page: number): Promise<ModeratorOrderList> {
  let url = '/moderator/orders?page=' + page + '&size=20'
  if (status !== '') {
    url += '&status=' + encodeURIComponent(status)
  }
  return api.get(url)
}

export async function getModeratorOrder(id: number): Promise<ModeratorOrder> {
  return api.get('/moderator/orders/' + id)
}

export async function shipOrder(id: number, courier: string, trackingNumber: string): Promise<ModeratorOrder> {
  return api.post('/moderator/orders/' + id + '/shipment', { courier: courier, trackingNumber: trackingNumber })
}

export async function markDelivered(id: number): Promise<ModeratorOrder> {
  return api.post('/moderator/orders/' + id + '/delivered')
}

export async function markCashPaid(id: number): Promise<ModeratorOrder> {
  return api.post('/moderator/orders/' + id + '/cash-payment')
}

export async function cancelOrder(id: number, reason: string): Promise<ModeratorOrder> {
  return api.post('/moderator/orders/' + id + '/cancel', { reason: reason })
}

export async function getReturns(status: string, page: number): Promise<ReturnList> {
  let url = '/moderator/returns?page=' + page + '&size=20'
  if (status !== '') {
    url += '&status=' + encodeURIComponent(status)
  }
  return api.get(url)
}

export async function approveReturn(id: number): Promise<ReturnItem> {
  return api.post('/moderator/returns/' + id + '/approve')
}

export async function rejectReturn(id: number): Promise<ReturnItem> {
  return api.post('/moderator/returns/' + id + '/reject')
}

export async function receiveReturn(id: number): Promise<ReturnItem> {
  return api.post('/moderator/returns/' + id + '/received')
}
