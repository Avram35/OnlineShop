// Mock podaci dok backend ne proradi.
// Isti oblik kao sto vraca GET /api/katalog/... (vidi api/types.ts).
import type { Attribute, Category, Product } from '../api/types'

export const mockCategories: Category[] = [
  { id: 1, naziv: 'Telefoni', roditeljId: null },
  { id: 2, naziv: 'Laptopovi', roditeljId: null },
  { id: 3, naziv: 'Televizori', roditeljId: null },
  { id: 4, naziv: 'Audio', roditeljId: null },
  { id: 5, naziv: 'Slušalice', roditeljId: 4 },
  { id: 6, naziv: 'Zvučnici', roditeljId: 4 },
  { id: 7, naziv: 'Oprema', roditeljId: null },
]

// karakteristike: id -> { naziv, vrednost }
const a = (id: number, naziv: string, vrednost: string): Attribute => ({ id, naziv, vrednost })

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
    id: 1, kategorijaId: 1, naziv: 'Samsung Galaxy A56 5G', cena: 49990, dostupno: 14, slikaUrl: null,
    opis: 'Ekran od 6.7" Super AMOLED, baterija 5000 mAh i brzo punjenje od 45 W.',
    karakteristike: [CRNA, RAM_8, MEM_256],
  },
  {
    id: 2, kategorijaId: 1, naziv: 'Samsung Galaxy S25', cena: 109990, dostupno: 6, slikaUrl: null,
    opis: 'Kompaktan flagship sa ekranom od 6.2" i trostrukom kamerom.',
    karakteristike: [PLAVA, RAM_12, MEM_256],
  },
  {
    id: 3, kategorijaId: 1, naziv: 'Apple iPhone 16', cena: 119990, dostupno: 3, slikaUrl: null,
    opis: 'Ekran od 6.1", čip A18 i dugme za kameru.',
    karakteristike: [CRNA, MEM_128],
  },
  {
    id: 4, kategorijaId: 1, naziv: 'Xiaomi Redmi Note 14 Pro', cena: 37990, dostupno: 21, slikaUrl: null,
    opis: 'Kamera od 200 MP, AMOLED ekran od 6.67" i punjenje od 45 W.',
    karakteristike: [SIVA, RAM_8, MEM_256],
  },
  {
    id: 5, kategorijaId: 1, naziv: 'Motorola moto g85', cena: 29990, dostupno: 0, slikaUrl: null,
    opis: 'Zakrivljeni pOLED ekran i 12 GB RAM-a za ovu cenu.',
    karakteristike: [PLAVA, RAM_12, MEM_256],
  },
  {
    id: 6, kategorijaId: 2, naziv: 'Lenovo IdeaPad Slim 3 15ABR8', cena: 69990, dostupno: 8, slikaUrl: null,
    opis: 'AMD Ryzen 5 7530U, Full HD ekran, bez operativnog sistema.',
    karakteristike: [SIVA, RAM_16, MEM_512, EKRAN_15],
  },
  {
    id: 7, kategorijaId: 2, naziv: 'ASUS Vivobook 15 X1504VA', cena: 74990, dostupno: 5, slikaUrl: null,
    opis: 'Intel Core i5-1335U, Full HD ekran, Windows 11 Home.',
    karakteristike: [PLAVA, RAM_16, MEM_512, EKRAN_15],
  },
  {
    id: 8, kategorijaId: 2, naziv: 'Apple MacBook Air 13" M3', cena: 149990, dostupno: 2, slikaUrl: null,
    opis: 'Čip M3, bez ventilatora, baterija do 18 sati.',
    karakteristike: [SIVA, RAM_16, MEM_256, EKRAN_13],
  },
  {
    id: 9, kategorijaId: 2, naziv: 'HP Victus 15 RTX 4050', cena: 119990, dostupno: 4, slikaUrl: null,
    opis: 'Gejmerski laptop: Intel Core i5, NVIDIA RTX 4050, ekran 144 Hz.',
    karakteristike: [CRNA, RAM_16, MEM_512, EKRAN_15],
  },
  {
    id: 10, kategorijaId: 3, naziv: 'Samsung 55" Crystal UHD 4K', cena: 59990, dostupno: 7, slikaUrl: null,
    opis: '4K Smart TV sa Tizen sistemom i podrškom za HDR10+.',
    karakteristike: [CRNA, EKRAN_55],
  },
  {
    id: 11, kategorijaId: 3, naziv: 'LG 50" UHD 4K webOS', cena: 49990, dostupno: 9, slikaUrl: null,
    opis: '4K Smart TV sa webOS sistemom i Magic daljinskim upravljačem.',
    karakteristike: [CRNA, EKRAN_50],
  },
  {
    id: 12, kategorijaId: 3, naziv: 'TCL 65" QLED Google TV', cena: 79990, dostupno: 3, slikaUrl: null,
    opis: 'QLED ekran, Dolby Vision i Google TV.',
    karakteristike: [CRNA, EKRAN_65],
  },
  {
    id: 13, kategorijaId: 5, naziv: 'Sony WH-1000XM5', cena: 44990, dostupno: 6, slikaUrl: null,
    opis: 'Bežične slušalice sa poništavanjem buke i baterijom do 30 sati.',
    karakteristike: [CRNA],
  },
  {
    id: 14, kategorijaId: 5, naziv: 'JBL Tune 520BT', cena: 5990, dostupno: 30, slikaUrl: null,
    opis: 'Lagane bežične slušalice, do 57 sati slušanja.',
    karakteristike: [BELA],
  },
  {
    id: 15, kategorijaId: 5, naziv: 'Apple AirPods 4', cena: 19990, dostupno: 12, slikaUrl: null,
    opis: 'Nove AirPods slušalice sa USB-C kutijicom.',
    karakteristike: [BELA],
  },
  {
    id: 16, kategorijaId: 6, naziv: 'JBL Flip 6', cena: 13990, dostupno: 10, slikaUrl: null,
    opis: 'Prenosivi zvučnik otporan na vodu (IP67), do 12 sati rada.',
    karakteristike: [PLAVA],
  },
  {
    id: 17, kategorijaId: 7, naziv: 'Logitech MX Master 3S', cena: 12990, dostupno: 15, slikaUrl: null,
    opis: 'Bežični miš sa tihim tasterima i senzorom od 8000 DPI.',
    karakteristike: [SIVA],
  },
  {
    id: 18, kategorijaId: 7, naziv: 'Anker punjač 65 W USB-C', cena: 5490, dostupno: 25, slikaUrl: null,
    opis: 'Punjač sa tri izlaza, dovoljno jak i za laptop.',
    karakteristike: [BELA],
  },
]
