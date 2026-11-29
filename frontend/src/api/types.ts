export type Role = 'KUPAC' | 'MODERATOR' | 'ADMIN'

export interface User {
  id: number
  ime: string
  prezime: string
  email: string
  uloga: Role
}

export interface Category {
  id: number
  naziv: string
  roditeljId: number | null
}

export interface Attribute {
  id: number
  naziv: string
  vrednost: string
}

export interface Product {
  id: number
  kategorijaId: number
  naziv: string
  opis: string | null
  cena: number
  slikaUrl: string | null
  dostupno: number
  karakteristike: Attribute[]
}

export interface CartItem {
  id: number
  proizvodId: number
  naziv: string
  slikaUrl: string | null
  cena: number
  kolicina: number
  dostupno: number
  iznos: number
}

export interface Cart {
  stavke: CartItem[]
  medjuzbir: number
  dostava: number
  ukupno: number
}

export type OrderStatus = 'KREIRANA' | 'U_OBRADI' | 'POSLATA' | 'ISPORUCENA' | 'OTKAZANA' | 'VRACENA'

export interface NewOrder {
  imePrimaoca: string
  telefon: string
  adresa: string
  email?: string
}

export interface OrderItem {
  naziv: string
  cena: number
  kolicina: number
}

export interface Shipment {
  kurir: string
  brojPracenja: string
}

export interface StatusChange {
  izStatusa: OrderStatus | null
  uStatus: OrderStatus
  vreme: string
}

export interface Order {
  id: number
  broj: string
  status: OrderStatus
  kreiranaAt: string
  imePrimaoca: string
  telefon: string
  adresa: string
  email: string
  stavke: OrderItem[]
  medjuzbir: number
  dostava: number
  ukupno: number
  posiljka: Shipment | null
  istorija: StatusChange[]
}
