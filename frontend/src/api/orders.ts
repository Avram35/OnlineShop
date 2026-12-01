import { api } from './client'
import type { NewOrder, Order, OrderCreated } from './types'

export async function createOrder(data: NewOrder): Promise<OrderCreated> {
  return api.post('/orders', data)
}

export async function getOrder(id: number): Promise<Order> {
  return api.get('/orders/' + id)
}

export async function cancelOrder(id: number): Promise<Order> {
  return api.post('/orders/' + id + '/cancel')
}

export async function trackOrder(number: string, email: string): Promise<Order> {
  return api.post('/orders/track', { number: number, email: email })
}
