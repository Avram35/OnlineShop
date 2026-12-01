import type { Attribute, Category, Product } from '../api/types'

export const mockCategories: Category[] = [
  { id: 1, name: 'Telefoni', children: [] },
  { id: 2, name: 'Laptopovi', children: [] },
  { id: 3, name: 'Televizori', children: [] },
  {
    id: 4,
    name: 'Audio',
    children: [
      { id: 5, name: 'Slušalice', children: [] },
      { id: 6, name: 'Zvučnici', children: [] },
    ],
  },
  { id: 7, name: 'Oprema', children: [] },
]

function a(id: number, name: string, value: string): Attribute {
  return { id: id, name: name, value: value }
}

const CRNA = a(1, 'Boja', 'Crna')
const BELA = a(2, 'Boja', 'Bela')
const SIVA = a(3, 'Boja', 'Siva')
const PLAVA = a(4, 'Boja', 'Plava')
const RAM_8 = a(10, 'RAM', '8 GB')
const RAM_12 = a(11, 'RAM', '12 GB')
const RAM_16 = a(12, 'RAM', '16 GB')
const MEM_128 = a(20, 'Memorija', '128 GB')
const MEM_256 = a(21, 'Memorija', '256 GB')
const MEM_512 = a(22, 'Memorija', '512 GB')
const EKRAN_13 = a(30, 'Dijagonala ekrana', '13.6"')
const EKRAN_15 = a(31, 'Dijagonala ekrana', '15.6"')
const EKRAN_50 = a(32, 'Dijagonala ekrana', '50"')
const EKRAN_55 = a(33, 'Dijagonala ekrana', '55"')
const EKRAN_65 = a(34, 'Dijagonala ekrana', '65"')

export const mockProducts: Product[] = [
  {
    id: 1, categoryId: 1, name: 'Samsung Galaxy A56 5G', price: 49990, available: 14, imageUrl: null,
    description: 'Ekran od 6.7" Super AMOLED, baterija 5000 mAh i brzo punjenje od 45 W.',
    attributes: [CRNA, RAM_8, MEM_256],
  },
  {
    id: 2, categoryId: 1, name: 'Samsung Galaxy S25', price: 109990, available: 6, imageUrl: null,
    description: 'Kompaktan flagship sa ekranom od 6.2" i trostrukom kamerom.',
    attributes: [PLAVA, RAM_12, MEM_256],
  },
  {
    id: 3, categoryId: 1, name: 'Apple iPhone 16', price: 119990, available: 3, imageUrl: null,
    description: 'Ekran od 6.1", čip A18 i dugme za kameru.',
    attributes: [CRNA, MEM_128],
  },
  {
    id: 4, categoryId: 1, name: 'Xiaomi Redmi Note 14 Pro', price: 37990, available: 21, imageUrl: null,
    description: 'Kamera od 200 MP, AMOLED ekran od 6.67" i punjenje od 45 W.',
    attributes: [SIVA, RAM_8, MEM_256],
  },
  {
    id: 5, categoryId: 1, name: 'Motorola moto g85', price: 29990, available: 0, imageUrl: null,
    description: 'Zakrivljeni pOLED ekran i 12 GB RAM-a za ovu cenu.',
    attributes: [PLAVA, RAM_12, MEM_256],
  },
  {
    id: 6, categoryId: 2, name: 'Lenovo IdeaPad Slim 3 15ABR8', price: 69990, available: 8, imageUrl: null,
    description: 'AMD Ryzen 5 7530U, Full HD ekran, bez operativnog sistema.',
    attributes: [SIVA, RAM_16, MEM_512, EKRAN_15],
  },
  {
    id: 7, categoryId: 2, name: 'ASUS Vivobook 15 X1504VA', price: 74990, available: 5, imageUrl: null,
    description: 'Intel Core i5-1335U, Full HD ekran, Windows 11 Home.',
    attributes: [PLAVA, RAM_16, MEM_512, EKRAN_15],
  },
  {
    id: 8, categoryId: 2, name: 'Apple MacBook Air 13" M3', price: 149990, available: 2, imageUrl: null,
    description: 'Čip M3, bez ventilatora, baterija do 18 sati.',
    attributes: [SIVA, RAM_16, MEM_256, EKRAN_13],
  },
  {
    id: 9, categoryId: 2, name: 'HP Victus 15 RTX 4050', price: 119990, available: 4, imageUrl: null,
    description: 'Gejmerski laptop: Intel Core i5, NVIDIA RTX 4050, ekran 144 Hz.',
    attributes: [CRNA, RAM_16, MEM_512, EKRAN_15],
  },
  {
    id: 10, categoryId: 3, name: 'Samsung 55" Crystal UHD 4K', price: 59990, available: 7, imageUrl: null,
    description: '4K Smart TV sa Tizen sistemom i podrškom za HDR10+.',
    attributes: [CRNA, EKRAN_55],
  },
  {
    id: 11, categoryId: 3, name: 'LG 50" UHD 4K webOS', price: 49990, available: 9, imageUrl: null,
    description: '4K Smart TV sa webOS sistemom i Magic daljinskim upravljačem.',
    attributes: [CRNA, EKRAN_50],
  },
  {
    id: 12, categoryId: 3, name: 'TCL 65" QLED Google TV', price: 79990, available: 3, imageUrl: null,
    description: 'QLED ekran, Dolby Vision i Google TV.',
    attributes: [CRNA, EKRAN_65],
  },
  {
    id: 13, categoryId: 5, name: 'Sony WH-1000XM5', price: 44990, available: 6, imageUrl: null,
    description: 'Bežične slušalice sa poništavanjem buke i baterijom do 30 sati.',
    attributes: [CRNA],
  },
  {
    id: 14, categoryId: 5, name: 'JBL Tune 520BT', price: 5990, available: 30, imageUrl: null,
    description: 'Lagane bežične slušalice, do 57 sati slušanja.',
    attributes: [BELA],
  },
  {
    id: 15, categoryId: 5, name: 'Apple AirPods 4', price: 19990, available: 12, imageUrl: null,
    description: 'Nove AirPods slušalice sa USB-C kutijicom.',
    attributes: [BELA],
  },
  {
    id: 16, categoryId: 6, name: 'JBL Flip 6', price: 13990, available: 10, imageUrl: null,
    description: 'Prenosivi zvučnik otporan na vodu (IP67), do 12 sati rada.',
    attributes: [PLAVA],
  },
  {
    id: 17, categoryId: 7, name: 'Logitech MX Master 3S', price: 12990, available: 15, imageUrl: null,
    description: 'Bežični miš sa tihim tasterima i senzorom od 8000 DPI.',
    attributes: [SIVA],
  },
  {
    id: 18, categoryId: 7, name: 'Anker punjač 65 W USB-C', price: 5490, available: 25, imageUrl: null,
    description: 'Punjač sa tri izlaza, dovoljno jak i za laptop.',
    attributes: [BELA],
  },
]
