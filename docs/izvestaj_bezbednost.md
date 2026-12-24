# Izveštaj za smer Bezbednost aplikacija

Online prodavnica tehnike, tim: Mihajlo Timotijević (frontend), Milan Avramović (backend).

Izveštaj ima dva dela:

1. Model pretnji (STRIDE) za glavni poslovni proces
2. Pentest sopstvene aplikacije: pronađene ranjivosti, stanje pre i posle ispravke

Sve navedene mere su urađene u kodu i nalaze se u grani `develop` i na serveru
(https://onlineshop-fin.belgiumcentral.cloudapp.azure.com).

---

## 1. Model pretnji (STRIDE)

### 1.1 Glavni poslovni proces

Kupac (prijavljen ili gost) pregleda katalog, dodaje proizvode u korpu, pravi porudžbinu,
plaća karticom preko provajdera ili bira plaćanje pouzećem, prati isporuku i po potrebi traži povraćaj.
Moderator obrađuje porudžbine i povraćaje, a admin upravlja korisnicima, katalogom i izveštajima.

### 1.2 Dijagram toka podataka

```mermaid
flowchart LR
    K[Kupac / gost] -->|HTTPS| C[Caddy<br/>HTTPS, HSTS]
    M[Moderator] -->|HTTPS| C
    A[Admin] -->|HTTPS| C
    C --> N[nginx<br/>React aplikacija, CSP]
    N -->|/api| B[Spring Boot backend<br/>sesija, CSRF, uloge]
    B --> D[(MariaDB<br/>nalozi, porudžbine, evidencija)]
    B --> P[Provajder plaćanja]
    B --> E[SMTP server<br/>mejlovi]
    B --> F[/Disk: slike proizvoda/]
```

Granice poverenja:

- između korisnika i servera (internet, sve ide preko HTTPS-a)
- između backenda i baze (baza nema port ka spolja, aplikacija koristi korisnika bez prava na DROP i ALTER)
- između backenda i provajdera plaćanja

### 1.3 Pretnje i mere zaštite

Oznake: S - lažno predstavljanje, T - menjanje podataka, R - poricanje, I - otkrivanje informacija,
D - uskraćivanje usluge, E - podizanje privilegija.

| # | STRIDE | Deo procesa | Pretnja | Mera zaštite | Gde je u kodu |
|---|---|---|---|---|---|
| 1 | S | Prijava | Napadač pogađa lozinku kupca (brute force, credential stuffing) | Najviše 20 pokušaja prijave po IP adresi u 15 minuta; posle 4 pogrešne lozinke za isti nalog čeka se 30 s, pa 1 min, pa 5 min; lozinke heširane BCrypt-om | `RateLimitFilter`, `LoginThrottle` |
| 2 | S | Prijava admina | Napadač dođe do lozinke admina i preuzme ceo sistem | Dvofaktorska prijava (TOTP kod iz aplikacije ili jedan od 10 rezervnih kodova); tajna se čuva šifrovana AES-GCM ključem iz `.env`; može se uključiti da bude obavezna | `TwoFactorService`, `TotpSecretCipher`, `ADMIN_2FA_REQUIRED` |
| 3 | S | Sesija | Krađa ili podmetanje kolačića sesije (session hijacking, session fixation) | Kolačić HttpOnly, Secure, SameSite=Lax; posle prijave se pravi novi ID sesije; ceo sajt samo preko HTTPS-a uz HSTS; na svakom zahtevu se proverava da nalog nije blokiran ili obrisan i da mu se uloga nije promenila | `application.yaml`, `LoginSession`, `SessionCheckFilter`, `Caddyfile` |
| 4 | S | Praćenje porudžbine (gost) | Napadač pogađa broj tuđe porudžbine i vidi ime, adresu i telefon kupca | Broj porudžbine ima 8 nasumičnih znakova (PO-2026-K7M2QX9R); traži se i email kupca; najviše 20 pokušaja u 15 minuta | `OrderService`, `RateLimitFilter` |
| 5 | T | Porudžbina | Kupac u zahtevu promeni cenu ili popust | Cena, PDV i ukupan iznos se uvek računaju na serveru iz baze, iznosi iz zahteva se ne koriste | `OrderService` |
| 6 | T | Sve izmene | CSRF: tuđi sajt šalje zahtev u ime prijavljenog korisnika (porudžbina, promena uloge) | CSRF token u kolačiću i zaglavlju za svaki POST/PUT/DELETE; kolačić sesije SameSite=Lax | `SecurityConfig`, `CsrfCookieFilter`, `frontend/src/api/client.ts` |
| 7 | T | Pretraga, forme | SQL injection kroz polja za pretragu ili prijavu | Svi upiti idu preko JPA sa parametrima, nema spajanja SQL teksta; validacija dužine i formata (`@Valid`) | repozitorijumi, DTO klase |
| 8 | T / E | Prikaz podataka | XSS: ubacivanje skripte u ime, adresu ili razlog povraćaja | React sam escape-uje tekst; CSP dozvoljava skripte samo sa našeg domena (`script-src 'self'`); SRI potpis za JS i CSS | `frontend/nginx.conf`, `frontend/sri.js` |
| 9 | R | Admin i moderator | Admin promeni ulogu ili blokira korisnika, a posle tvrdi da nije | Evidencija događaja: ko, kada, sa koje IP adrese, stara i nova vrednost; tabela je samo za upis (trigger u bazi ne dozvoljava izmenu ni brisanje); čuva se godinu dana | `AuditService`, `V7__audit_log.sql`, `V9__audit_log_retention.sql` |
| 10 | I | Zaboravljena lozinka | Link sa tokenom za novu lozinku završi u logu servera | Token se nikad ne upisuje u log; link se šalje samo mejlom | `PasswordService`, `MailService` |
| 11 | I | Server | Na serveru se vide Swagger dokumentacija i razvojna podešavanja | Server radi sa `prod` profilom; Swagger postoji samo u `dev` profilu | `docker-compose.prod.yml`, `application-dev.yaml` |
| 12 | I | Brisanje naloga | Lični podaci kupca ostaju posle brisanja naloga (GDPR) | Kupac sam briše nalog uz lozinku; ime, email, telefon i adrese se anonimizuju, porudžbine ostaju zbog knjigovodstva | `AccountDeletionService` |
| 13 | I / T | Pregledač | Clickjacking, MIME sniffing, curenje adrese stranice drugim sajtovima | X-Frame-Options DENY, `frame-ancestors 'none'`, X-Content-Type-Options nosniff, Referrer-Policy no-referrer, COOP, COEP, CORP | `frontend/nginx.conf`, `SecurityConfig` |
| 14 | D | Porudžbina, registracija | Masovno pravljenje porudžbina koje zauzimaju zalihe ili masovna registracija | Ograničenje: porudžbine i registracija po 10 u 15 minuta po IP adresi; neplaćena rezervacija zaliha ističe | `RateLimitFilter`, `ReservationExpiryJob` |
| 15 | D | Prijava | Napadač namerno zaključa tuđi nalog pogrešnim lozinkama | Nalog se ne zaključava trajno nego se prijava usporava; vlasnik koji se već prijavljivao sa svog uređaja (kolačić poznatog uređaja) nije pogođen usporavanjem koje pravi napadač | `LoginThrottle`, `KnownDeviceCookie` |
| 16 | E | Admin API | Kupac ili moderator pozove admin funkcije direktno preko API-ja | Uloga se proverava na serveru za svaku putanju (`/api/admin/**` samo ADMIN, `/api/moderator/**` MODERATOR); frontend sakriva meni, ali to nije zaštita | `SecurityConfig`, `RoleAccess`, `SecurityRulesTest` |
| 17 | E | Porudžbine | IDOR: kupac promeni ID u adresi i vidi tuđu porudžbinu | Server proverava da je porudžbina ulogovanog kupca (ili gosta iz iste sesije); inače vraća 404 | `OrderService.canAccess` |
| 18 | E | Slike proizvoda | Admin nalog (ili napadač sa njim) otpremi skriptu umesto slike | Tip fajla se određuje iz sadržaja (magic bytes), dozvoljeni samo JPG, PNG i WebP do 2 MB; ime fajla pravi server (UUID) | `ProductImageStorage` |

### 1.4 Zaključavanje naloga

Za zaštitu od pogađanja lozinke odlučili smo se za privremeno zaključavanje sa rastućim trajanjem
(usporavanje), a ne za potpuno zaključavanje naloga. Posle 4 pogrešne lozinke sledeći pokušaj je
moguć tek posle 30 sekundi, zatim posle 1 minuta, a zatim na svakih 5 minuta. Posle 15 minuta bez
pokušaja brojanje kreće ispočetka.

Razlozi:

- Potpuno zaključavanje može da zloupotrebi svako ko zna tuđi email: dovoljno je nekoliko puta
  uneti pogrešnu lozinku i pravi vlasnik više ne može da se prijavi. Tako zaštita postaje napad
  uskraćivanjem usluge (pretnja 15), a napadač može da zaključa i admina ili sve kupce redom.
- Usporavanje i dalje sprečava pogađanje: napadač može da proba najviše oko 12 lozinki na sat po
  nalogu, uz ograničenje od 20 pokušaja u 15 minuta po IP adresi.
- Vlasnik koji se već prijavljivao sa svog uređaja ima kolačić poznatog uređaja, pa ga usporavanje
  koje izaziva napadač ne pogađa.
- Nije potrebno da admin ručno otključava naloge.
- Ovakav pristup (ograničavanje i usporavanje umesto trajnog zaključavanja) preporučuju OWASP i
  NIST SP 800-63B.

---

## 2. Pentest sopstvene aplikacije

### 2.1 Način rada

Aplikaciju smo testirali na lokalnom Docker okruženju i na serveru. Korišćeni su:

- MDN HTTP Observatory i PageSpeed Insights (zaglavlja i podešavanja servera)
- alati za programere u pregledaču (Network, Application, Console)
- `curl` za slanje zahteva mimo frontenda
- pregled koda, konfiguracije i logova kontejnera

Za svaku ranjivost je napisan test koji proverava da ispravka radi.

### 2.2 Pregled pronađenih ranjivosti

| # | Ranjivost | Rizik | Ispravka |
|---|---|---|---|
| 1 | Slaba bezbednosna zaglavlja i CSP | Nizak | commit 86a5246, 37108e6, d66096c |
| 2 | Pogodiv broj porudžbine | Srednji | PR #45 (bb4670e), PR #37 |
| 3 | Token za novu lozinku u logu | Visok | PR #44 (0e2eba2), 69eb050, 858de0f |
| 4 | Server radi sa razvojnim profilom, Swagger dostupan | Srednji | PR #44 (0e2eba2), PR #46 |
| 5 | Neograničeno pogađanje lozinke | Visok | PR #37 (5d9d0ad), PR #47 (bc786ff), 7453229 |
| 6 | Admin nalog zaštićen samo lozinkom | Visok | PR #49, PR #55 |
| 7 | Lozinke baze u repozitorijumu | Srednji | PR #32 (3fc88d8), ed0cc23 |

### 2.3 Opis ranjivosti

#### Ranjivost 1: Slaba bezbednosna zaglavlja i CSP

**Pre:** sajt je slao osnovna zaglavlja, ali je CSP bio preširok: `default-src 'self'`, stilovi
sa `'unsafe-inline'` i slike sa `data:`. Nisu postojali Permissions-Policy, Cross-Origin-Opener-Policy
ni Cross-Origin-Resource-Policy, a JS i CSS fajlovi nisu imali SRI potpis. `'unsafe-inline'` znači
da bi ubačen kod u stranici mogao da menja izgled stranice (npr. lažna forma preko prave), a bez
SRI-ja pregledač ne može da proveri da fajl nije izmenjen. MDN Observatory je dao ocenu **110**.

![Observatory pre ispravke](slike/observatory_pre.png)

*Slika 1. MDN Observatory pre ispravke: 110/100*

**Ispravka:** u `frontend/nginx.conf` CSP je postavljen na `default-src 'none'` i za svaku vrstu
sadržaja je dozvoljen samo naš domen, bez `'unsafe-inline'`. Dodati su Permissions-Policy, COOP,
COEP i CORP. Skripta `frontend/sri.js` posle build-a dodaje SRI potpis za JS i CSS. Caddy šalje HSTS.
Backend za `/api/**` šalje CSP `default-src 'none'; frame-ancestors 'none'`.

**Posle:** Observatory **150** posle zaglavlja, a **155** kada je dodat i SRI.

![Observatory posle ispravke](slike/observatory_posle.png)

*Slika 2. MDN Observatory posle ispravke zaglavlja: 150/100*

Test: `SecurityHeadersTest`.

#### Ranjivost 2: Pogodiv broj porudžbine

**Pre:** broj porudžbine je bio `PO-2026-NNNN`, gde su poslednje 4 cifre nasumične, odnosno samo
10.000 mogućnosti. Gost prati porudžbinu na stranici `/pracenje` sa brojem i emailom. Ko zna email
žrtve, mogao je da proba sve brojeve i vidi ime, adresu i telefon iz porudžbine.

**Ispravka:** broj sada ima 8 nasumičnih znakova iz skupa od 31 znaka bez sličnih slova i cifara
(npr. `PO-2026-K7M2QX9R`), što je oko 8,5 · 10^11 mogućnosti. Praćenje je ograničeno na
20 pokušaja u 15 minuta po IP adresi.

**Posle:** pogađanje nije izvodljivo. Test: `SecurityRulesTest`, `RateLimitFilterTest`.

#### Ranjivost 3: Token za novu lozinku u logu

**Pre:** kada korisnik zatraži novu lozinku, backend je ceo link sa tokenom upisivao u log
(dok slanje mejla nije bilo urađeno). Ko ima pristup logovima servera (npr. `docker compose logs`)
mogao je da postavi novu lozinku za bilo koji nalog, pa i za admina. U log je upisivan i email admina
pri prvom pokretanju.

**Ispravka:** link se upisuje u log samo u `dev` profilu na lokalnom računaru, na serveru nikad.
Token i email admina se više ne upisuju u log. Link se šalje mejlom.

**Posle:** u logu servera nema tokena. Test: `PasswordServiceLogTest`.

#### Ranjivost 4: Server radi sa razvojnim profilom

**Pre:** na serveru je backend radio sa `dev` profilom, kao lokalno. To znači da je link za novu
lozinku išao u log (ranjivost 3) i da bi Swagger dokumentacija, kada je dodata, bila javno dostupna
i pokazala napadaču sve putanje API-ja.

**Ispravka:** u `docker-compose.prod.yml` je postavljen `SPRING_PROFILES_ACTIVE: prod`.
Swagger je uključen samo u `application-dev.yaml`.

**Posle:** na serveru `/v3/api-docs` i `/swagger-ui` ne postoje. Test: `SwaggerDevTest`.

#### Ranjivost 5: Neograničeno pogađanje lozinke

**Pre:** `/api/auth/login` nije imao nikakvo ograničenje, pa je napadač mogao da šalje neograničen
broj pokušaja i pogađa lozinke. Isto je važilo za registraciju, praćenje porudžbine i zahtev za novu lozinku.

**Ispravka:**

- ograničenje po IP adresi za osetljive putanje (prijava 20, registracija 10, porudžbina 10,
  praćenje 20, nova lozinka 10 zahteva u 15 minuta), odgovor 429 sa `Retry-After`
- usporavanje po nalogu: posle 4 pogrešne lozinke 30 s, pa 1 min, pa 5 min
- isto usporavanje za staru lozinku pri promeni lozinke i brisanju naloga

**Posle:** 21. pokušaj prijave sa iste adrese dobija 429. Test: `RateLimitFilterTest`,
`LoginThrottleTest`, `LoginThrottleControllerTest`.

#### Ranjivost 6: Admin nalog zaštićen samo lozinkom

**Pre:** admin je mogao da se prijavi samo lozinkom. Ako bi lozinka procurela, napadač bi imao
pristup korisnicima, ulogama, katalogu i izveštajima.

**Ispravka:** dvofaktorska prijava. Admin skenira QR kod u aplikaciji (npr. Google Authenticator)
i dobija 10 rezervnih kodova. Posle lozinke backend vraća 202 i traži kod. Tajna se u bazi čuva
šifrovana (AES-GCM), rezervni kodovi heširani. Podešavanjem `ADMIN_2FA_REQUIRED=true` admin bez
uključene 2FA ne može da koristi admin funkcije.

**Posle:** bez koda iz aplikacije nema prijave. Test: `TwoFactorLoginTest`,
`AdminTwoFactorControllerTest`, `TwoFactorRequiredTest`, `TotpSecretCipherTest`.

#### Ranjivost 7: Lozinke baze u repozitorijumu

**Pre:** lozinke korisnika baze bile su upisane u `docker-compose.yml` i `db/init/01-db-users.sql`,
a kasnije i u skripti `db/test/check_rules.sh`. Repozitorijum je na GitHub-u, pa ih vidi svako ko
ima pristup.

**Ispravka:** sve lozinke se čitaju iz `.env`, koji nije u git-u (u repozitorijumu je samo
`.env.example` sa praznim vrednostima). Skripta koristi promenljivu `MYSQL_PWD`.
Na serveru se koriste nove lozinke koje nikad nisu bile u repozitorijumu.

**Posle:** u repozitorijumu nema lozinki ni ključeva.

---

## Korišćenje AI alata

Pri pisanju dela koda i ovog izveštaja korišćen je AI asistent (Claude) za predloge i proveru.
Sve izmene su pregledane, testirane i objašnjene od strane člana tima koji ih je predao.
