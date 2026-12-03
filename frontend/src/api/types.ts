export type Role = 'CUSTOMER' | 'MODERATOR' | 'ADMIN'

export interface User {
  id: number
  firstName: string
  lastName: string
  email: string
  role: Role
}

export interface Category {
  id: number
  name: string
  children: Category[]
}

export interface ProductListItem {
  id: number
  name: string
  price: number
  imageUrl: string | null
  available: number
}

export interface ProductList {
  items: ProductListItem[]
  page: number
  size: number
  totalItems: number
  totalPages: number
}

export interface Attribute {
  id: number
  name: string
  value: string
}

export interface AttributeValue {
  id: number
  value: string
}

export interface AttributeGroup {
  name: string
  values: AttributeValue[]
}

export interface Product {
  id: number
  categoryId: number
  name: string
  description: string | null
  price: number
  imageUrl: string | null
  available: number
  attributes: Attribute[]
}

export interface AdminProductListItem {
  id: number
  name: string
  categoryId: number
  price: number
  active: boolean
  quantity: number
  reserved: number
  available: number
}

export interface AdminProduct {
  id: number
  categoryId: number
  name: string
  description: string | null
  price: number
  vatRate: number
  imageUrl: string | null
  active: boolean
  quantity: number
  reserved: number
  available: number
  attributes: Attribute[]
}

export interface ProductRequest {
  categoryId: number
  name: string
  description: string
  price: number
  vatRate: number
  imageUrl: string | null
  attributeIds: number[]
}

export interface CartItem {
  id: number
  productId: number
  name: string
  imageUrl: string | null
  price: number
  quantity: number
  available: number
  amount: number
}

export interface Cart {
  items: CartItem[]
  subtotal: number
  shippingFee: number
  total: number
}

export type OrderStatus = 'CREATED' | 'PROCESSING' | 'SHIPPED' | 'DELIVERED' | 'CANCELLED' | 'RETURNED'

export interface NewOrder {
  recipientName: string
  phone: string
  address: string
  email?: string
}

export interface OrderCreated {
  id: number
  number: string
  status: OrderStatus
  total: number
  reservationExpiresAt: string | null
}

export interface OrderSummary {
  id: number
  number: string
  status: OrderStatus
  createdAt: string
  total: number
}

export interface OrderItem {
  name: string
  price: number
  quantity: number
  amount: number
}

export interface Shipment {
  courier: string
  trackingNumber: string
  shippedAt: string | null
  deliveredAt: string | null
}

export interface StatusChange {
  fromStatus: OrderStatus | null
  toStatus: OrderStatus
  changedAt: string
}

export interface Order {
  id: number
  number: string
  status: OrderStatus
  createdAt: string
  reservationExpiresAt: string | null
  recipientName: string
  phone: string
  address: string
  email: string
  items: OrderItem[]
  subtotal: number
  shippingFee: number
  total: number
  shipment: Shipment | null
  returnRequest: ReturnInfo | null
  history: StatusChange[]
}

export interface ReturnInfo {
  status: string
  reason: string
  requestedAt: string
  processedAt: string | null
  receivedAt: string | null
}

export interface ModeratorOrderItem {
  id: number
  number: string
  status: OrderStatus
  createdAt: string
  recipientName: string
  total: number
  paymentMethod: string | null
  paid: boolean
}

export interface ModeratorOrder {
  order: Order
  paymentMethod: string | null
  paid: boolean
  refunded: number
}

export interface ReturnItem {
  id: number
  orderId: number
  orderNumber: string
  reason: string
  status: string
  requestedAt: string
  processedAt: string | null
  receivedAt: string | null
  refunded: number
}

export interface UnavailableItem {
  productId: number
  name: string
  available: number
}

export interface AdminUser {
  id: number
  firstName: string
  lastName: string
  email: string
  role: Role
  active: boolean
}

export interface SalesRow {
  month: string
  paid: number
  refunded: number
  net: number
  orders: number
}

export interface ProductSalesRow {
  productId: number
  name: string
  quantity: number
  revenue: number
}

export interface CustomerRow {
  userId: number
  firstName: string
  lastName: string
  email: string
  orders: number
  spent: number
}

export interface CardData {
  number: string
  holderName: string
  expiryMonth: number
  expiryYear: number
  cvc: string
}

export interface PaymentData {
  method: string
  card?: CardData
}
