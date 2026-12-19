import { api } from './client'
import type { NewOrder, Order, OrderCreated, OrderSummary, PaymentData } from './types'

export async function createOrder(data: NewOrder): Promise<OrderCreated> {
  return api.post('/orders', data)
}

export async function getOrder(id: number): Promise<Order> {
  return api.get('/orders/' + id)
}

export async function cancelOrder(id: number): Promise<Order> {
  return api.post('/orders/' + id + '/cancel')
}

export async function payOrder(id: number, data: PaymentData): Promise<Order> {
  return api.post('/orders/' + id + '/payment', data)
}

export async function requestReturn(id: number, reason: string): Promise<Order> {
  return api.post('/orders/' + id + '/return', { reason: reason })
}

export async function trackOrder(number: string, email: string): Promise<Order> {
  return api.post('/orders/track', { number: number, email: email })
}

export interface OrderList {
  items: OrderSummary[]
  page: number
  size: number
  totalItems: number
  totalPages: number
}

export async function getMyOrders(page: number): Promise<OrderList> {
  return api.get('/orders?page=' + page + '&size=10')
}
