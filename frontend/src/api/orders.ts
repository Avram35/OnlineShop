import { api } from './client'
import type { NewOrder, Order, OrderCreated } from './types'

export async function createOrder(data: NewOrder): Promise<OrderCreated> {
  return api.post('/orders', data)
}

export async function getOrder(id: number): Promise<Order> {
  return api.get('/orders/' + id)
}
