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
    subgraph Internet
        K[Kupac / gost]
        M[Moderator]
        A[Admin]
    end
    subgraph Server["Server (Docker mreža)"]
        C[Caddy<br/>HTTPS, HSTS]
        N[nginx<br/>React aplikacija, CSP]
        B[Spring Boot backend<br/>sesija, CSRF, uloge]
        D[(MariaDB<br/>nalozi, porudžbine, evidencija)]
        P[Provajder plaćanja]
        F[/Disk: slike proizvoda/]
    end
    E[SMTP server<br/>mejlovi]
    K -->|HTTPS| C
    M -->|HTTPS| C
    A -->|HTTPS| C
    C -->|granica 1| N
    N -->|/api| B
    B -->|granica 2| D
    B -->|granica 3| P
    B -->|granica 4| E
    B --> F
```

Granice poverenja:

1. **Između korisnika i servera:** internet, sve ide preko HTTPS-a. Samo Caddy ima otvorene portove
   80 i 443, a svaki zahtev se smatra nepouzdanim dok backend ne proveri sesiju, CSRF token i ulogu.
2. **Između backenda i baze:** baza nema port ka spolja, a aplikacija koristi korisnika bez prava na
   DROP i ALTER (izmene šeme radi poseban korisnik za migracije).
3. **Između backenda i provajdera plaćanja:** provajder je u internoj Docker mreži; backend mu šalje
   iznos iz baze i ne veruje iznosu iz zahteva kupca.
4. **Između backenda i SMTP servera:** spoljni servis, šalje mu se samo sadržaj mejla.

### 1.3 Pretnje i mere zaštite

Oznake: S - lažno predstavljanje, T - menjanje podataka, R - poricanje, I - otkrivanje informacija,
D - uskraćivanje usluge, E - podizanje privilegija.

Rizik je procenjen za slučaj da mera zaštite ne postoji, kao verovatnoća × uticaj:

| Verovatnoća \ Uticaj | Mali | Srednji | Veliki |
|---|---|---|---|
| **Velika** | Srednji | Visok | Visok |
| **Srednja** | Nizak | Srednji | Visok |
| **Mala** | Nizak | Nizak | Srednji |

Verovatnoća zavisi od toga koliko je napad lak (da li je dovoljan pregledač ili `curl`, da li treba
nalog), a uticaj od toga šta napadač dobija (podaci jednog kupca, novac, ceo sistem).

| # | STRIDE | Deo procesa | Pretnja | Rizik | Mera zaštite | Gde je u kodu |
|---|---|---|---|---|---|---|
| 1 | S | Prijava | Napadač pogađa lozinku kupca (brute force, credential stuffing) | Visok | Najviše 20 pokušaja prijave po IP adresi u 15 minuta; posle 5 pogrešnih lozinki za isti nalog čeka se 30 s, pa 1 min, pa 5 min; lozinke heširane BCrypt-om | `RateLimitFilter`, `LoginThrottle` |
| 2 | S | Prijava admina | Napadač dođe do lozinke admina i preuzme ceo sistem | Visok | Dvofaktorska prijava (TOTP kod iz aplikacije ili jedan od 10 rezervnih kodova); tajna se čuva šifrovana AES-GCM ključem iz `.env`; može se uključiti da bude obavezna | `TwoFactorService`, `TotpSecretCipher`, `ADMIN_2FA_REQUIRED` |
| 3 | S | Sesija | Krađa ili podmetanje kolačića sesije (session hijacking, session fixation) | Srednji | Kolačić HttpOnly, Secure, SameSite=Lax; posle prijave se pravi novi ID sesije; ceo sajt samo preko HTTPS-a uz HSTS; na svakom zahtevu se proverava da nalog nije blokiran ili obrisan i da mu se uloga nije promenila | `application.yaml`, `LoginSession`, `SessionCheckFilter`, `Caddyfile` |
| 4 | S | Praćenje porudžbine (gost) | Napadač pogađa broj tuđe porudžbine i vidi ime, adresu i telefon kupca | Srednji | Broj porudžbine ima 8 nasumičnih znakova (PO-2026-K7M2QX9R); traži se i email kupca; najviše 20 pokušaja u 15 minuta | `OrderService`, `RateLimitFilter` |
| 5 | T | Porudžbina | Kupac u zahtevu promeni cenu ili popust | Visok | Cena, PDV i ukupan iznos se uvek računaju na serveru iz baze, iznosi iz zahteva se ne koriste | `OrderService` |
| 6 | T | Sve izmene | CSRF: tuđi sajt šalje zahtev u ime prijavljenog korisnika (porudžbina, promena uloge) | Srednji | CSRF token u kolačiću i zaglavlju za svaki POST/PUT/DELETE; kolačić sesije SameSite=Lax | `SecurityConfig`, `CsrfCookieFilter`, `frontend/src/api/client.ts` |
| 7 | T | Pretraga, forme | SQL injection kroz polja za pretragu ili prijavu | Visok | Svi upiti (JPA, a za izveštaje `NamedParameterJdbcTemplate`) koriste parametre, vrednosti od korisnika se nikad ne spajaju u SQL tekst; validacija dužine i formata (`@Valid`) | repozitorijumi, `ReportService`, DTO klase |
| 8 | T / E | Prikaz podataka | XSS: ubacivanje skripte u ime, adresu ili razlog povraćaja | Srednji | React sam escape-uje tekst; CSP dozvoljava skripte samo sa našeg domena (`script-src 'self'`); SRI potpis za JS i CSS | `frontend/nginx.conf`, `frontend/sri.js` |
| 9 | R | Admin i moderator | Admin promeni ulogu ili blokira korisnika, ili moderator promeni status porudžbine, a posle tvrdi da nije | Srednji | Evidencija događaja: ko, kada, sa koje IP adrese, stara i nova vrednost; tabela je samo za upis (trigger u bazi ne dozvoljava izmenu ni brisanje); čuva se godinu dana. Promene statusa porudžbine se posebno beleže u istoriji porudžbine (ko i kada) | `AuditService`, `OrderStatusHistory`, `V7__audit_log.sql`, `V9__audit_log_retention.sql` |
| 10 | I | Zaboravljena lozinka | Link sa tokenom za novu lozinku završi u logu servera | Visok | Na serveru se token nikad ne upisuje u log, link se šalje samo mejlom (u log ide jedino u `dev` profilu na lokalnom računaru); nginx u log upisuje adresu bez parametara | `PasswordService`, `MailService`, `frontend/nginx.conf` |
| 11 | I | Server | Na serveru se vide Swagger dokumentacija i razvojna podešavanja | Srednji | Server radi sa `prod` profilom; Swagger postoji samo u `dev` profilu | `docker-compose.prod.yml`, `application-dev.yaml` |
| 12 | I | Brisanje naloga | Lični podaci kupca ostaju posle brisanja naloga (GDPR) | Srednji | Kupac sam briše nalog uz lozinku; ime, email, telefon i adrese se anonimizuju, porudžbine ostaju zbog knjigovodstva | `AccountDeletionService` |
| 13 | I / T | Pregledač | Clickjacking, MIME sniffing, curenje adrese stranice drugim sajtovima | Nizak | X-Frame-Options DENY, `frame-ancestors 'none'`, X-Content-Type-Options nosniff, Referrer-Policy no-referrer, COOP, COEP, CORP | `frontend/nginx.conf`, `SecurityConfig` |
| 14 | D | Porudžbina, registracija | Masovno pravljenje porudžbina koje zauzimaju zalihe ili masovna registracija | Srednji | Ograničenje: porudžbine i registracija po 10 u 15 minuta po IP adresi; neplaćena rezervacija zaliha ističe; kupac može imati najviše 3 neplaćene porudžbine | `RateLimitFilter`, `ReservationExpiryJob`, `OrderService` |
| 15 | D | Prijava | Napadač namerno zaključa tuđi nalog pogrešnim lozinkama | Srednji | Nalog se ne zaključava trajno nego se prijava usporava; vlasnik koji se već prijavljivao sa svog uređaja (kolačić poznatog uređaja) nije pogođen usporavanjem koje pravi napadač | `LoginThrottle`, `KnownDeviceCookie` |
| 16 | E | Admin API | Kupac ili moderator pozove admin funkcije direktno preko API-ja | Visok | Uloga se proverava na serveru za svaku putanju (`/api/admin/**` samo ADMIN, `/api/moderator/**` MODERATOR); frontend sakriva meni, ali to nije zaštita | `SecurityConfig`, `RoleAccess`, `SecurityRulesTest` |
| 17 | E | Porudžbine | IDOR: kupac promeni ID u adresi i vidi tuđu porudžbinu | Visok | Server proverava da je porudžbina ulogovanog kupca (ili gosta iz iste sesije); inače vraća 404 | `OrderService.canAccess` |
| 18 | E | Slike proizvoda | Admin nalog (ili napadač sa njim) otpremi skriptu umesto slike | Srednji | Tip fajla se određuje iz sadržaja (magic bytes), dozvoljeni samo JPG, PNG i WebP do 2 MB; ime fajla pravi server (UUID) | `ProductImageStorage` |
| 19 | T | Korpa | Napadač menja korpu drugog gosta ili šalje negativnu ili ogromnu količinu | Srednji | Korpa gosta je vezana za nasumičan token od 256 bita u HttpOnly kolačiću; količina mora biti od 1 do 99, najviše 50 stavki; stanje na lageru se proverava pri porudžbini | `GuestCartCookie`, `CartService` |
| 20 | T | Plaćanje | Kupac u zahtevu za plaćanje pošalje manji iznos od cene porudžbine | Visok | Iznos koji se šalje provajderu backend uzima iz porudžbine u bazi; iz zahteva se koriste samo podaci kartice | `PaymentService` |
| 21 | T / D | Plaćanje | Dvostruko plaćanje paralelnim zahtevima ili probanje ukradenih kartica | Srednji | Porudžbina se pri plaćanju zaključava u bazi (`SELECT ... FOR UPDATE`) i plaća se samo iz statusa CREATED; najviše 5 neuspešnih pokušaja po porudžbini; 20 zahteva u 15 minuta po IP adresi | `PaymentService`, `RateLimitFilter` |
| 22 | I | Plaćanje | Broj kartice ostane u bazi ili u logu | Visok | Podaci kartice se ne čuvaju u bazi (čuva se samo ID transakcije); pri ispisu objekta kartica se prikazuje kao `****` | `CardRequest`, `Payment` |
| 23 | S | Plaćanje | Lažan odgovor provajdera plaćanja („APPROVED“) | Nizak | Provajder je u internoj Docker mreži i nema port ka spolja; iznos i broj porudžbine šalje backend | `PaymentProviderClient`, `docker-compose.prod.yml` |
| 24 | R | Dostava | Moderator označi porudžbinu kao poslatu ili isporučenu, a posle tvrdi da nije | Srednji | Svaka promena statusa se upisuje u istoriju porudžbine (ko i kada); menjati može samo uloga MODERATOR | `OrderStatusHistory`, `ModeratorOrderController` |
| 25 | T | Povraćaj | Zahtev za povraćaj posle roka ili dvostruka refundacija | Srednji | Rok od 14 dana od isporuke proverava server; jedan zahtev po porudžbini (jedinstveni ključ u bazi); refundacija zaključava uplate i vraća najviše preostali iznos | `ReturnService`, `RefundService` |

### 1.4 Zaključavanje naloga

Za zaštitu od pogađanja lozinke odlučili smo se za privremeno zaključavanje sa rastućim trajanjem
(usporavanje), a ne za potpuno zaključavanje naloga. Posle 5 pogrešnih lozinki sledeći pokušaj je
moguć tek posle 30 sekundi, zatim posle 1 minuta, a zatim na svakih 5 minuta. Posle 15 minuta bez
pokušaja brojanje kreće ispočetka.

Razlozi:

- Potpuno zaključavanje može da zloupotrebi svako ko zna tuđi email: dovoljno je nekoliko puta
  uneti pogrešnu lozinku i pravi vlasnik više ne može da se prijavi. Tako zaštita postaje napad
  uskraćivanjem usluge (pretnja 15), a napadač može da zaključa i admina ili sve kupce redom.
- Usporavanje i dalje sprečava pogađanje: i kad napadač pravi pauze od 15 minuta da bi se brojač
  obrisao, može da proba najviše oko 25 lozinki na sat po nalogu, bez obzira na broj IP adresa.
  Uz to važi i ograničenje od 20 pokušaja u 15 minuta po IP adresi.
- Vlasnik koji se već prijavljivao sa svog uređaja ima kolačić poznatog uređaja, pa ga usporavanje
  koje izaziva napadač ne pogađa.
- Nije potrebno da admin ručno otključava naloge.
- [NIST SP 800-63B](https://pages.nist.gov/800-63-4/sp800-63b.html) traži ograničenje broja
  neuspelih pokušaja i kao jednu od mera navodi sve duže čekanje.
  [OWASP](https://cheatsheetseries.owasp.org/cheatsheets/Authentication_Cheat_Sheet.html) navodi i
  zaključavanje naloga, ali upozorava da ono može da se zloupotrebi za uskraćivanje usluge.

### 1.5 Preostali rizici

Mere smanjuju rizik, ali ga ne uklanjaju potpuno. Svesni smo sledećeg:

- **Credential stuffing sa mnogo IP adresa** (pretnja 1): napadač sa mnogo adresa i listom
  procurelih lozinki može da proba po nekoliko lozinki za mnogo naloga. Usporavanje po nalogu to
  ograničava, ali ne sprečava potpuno.
- **Zalihe koje drže gosti** (pretnja 14): gost sa različitim email adresama može da napravi više
  neplaćenih porudžbina koje drže robu 30 minuta. Ograničava ga 10 porudžbina u 15 minuta po IP adresi.
- **Odgovor provajdera nije potpisan** (pretnja 23): oslanjamo se na to da je provajder u internoj mreži.
- **Potezi moderatora** (pretnja 24): status porudžbine je zabeležen u istoriji, ali evidentiranje
  gotovine i odluke o povraćaju još nisu u evidenciji događaja.
- **Registracija otkriva da li nalog postoji**: poruka „Nalog sa ovim emailom već postoji“ je ostavljena
  zbog lakšeg korišćenja; prijava i zahtev za novu lozinku ne otkrivaju da li nalog postoji.

---

## 2. Pentest sopstvene aplikacije

### 2.1 Način rada

**Obim:** cela aplikacija: frontend, REST API backenda, konfiguracija nginx-a i Caddy-ja, Docker
okruženje i repozitorijum. Testirani su svi delovi glavnog procesa (prijava, korpa, porudžbina,
plaćanje, dostava, povraćaj) i admin i moderator funkcije. Provajder plaćanja je naš simulator.

**Period:** od 16. do 24. decembra 2026, na lokalnom Docker okruženju i na serveru.

**Postupak:** za svaku kategoriju iz OWASP Top 10 (2021) proverili smo da li se odnosi na našu
aplikaciju, pokušali napad, a pronađene probleme ispravili i ponovo testirali (tabela u 2.4).

**Alati:**

- MDN HTTP Observatory i PageSpeed Insights (zaglavlja i podešavanja servera)
- alati za programere u pregledaču (Network, Application, Console)
- `curl` za slanje zahteva mimo frontenda (promena parametara, ponavljanje zahteva, masovni pokušaji)
- pregled koda, konfiguracije, git istorije i logova kontejnera

Za ranjivosti 2-6 i za zaglavlja backenda postoje automatski testovi koji proveravaju ispravku.
Zaglavlja koja šalje nginx (CSP, SRI) proverena su Observatory-jem i `curl`-om, a ranjivost 7
pregledom repozitorijuma.

### 2.2 Pregled pronađenih ranjivosti

| # | Ranjivost | OWASP Top 10 | Rizik | Ispravka |
|---|---|---|---|---|
| 1 | Slaba bezbednosna zaglavlja i CSP | A05 Security Misconfiguration | Nizak | commit 86a5246, 37108e6, d66096c |
| 2 | Pogodiv broj porudžbine | A04 Insecure Design | Srednji | PR #45 (bb4670e), PR #37 |
| 3 | Token za novu lozinku u logu | A09 Logging and Monitoring Failures | Visok | PR #44 (0e2eba2), 69eb050, 858de0f |
| 4 | Server radi sa razvojnim profilom | A05 Security Misconfiguration | Srednji | PR #44 (0e2eba2) |
| 5 | Neograničeno pogađanje lozinke | A07 Identification and Authentication Failures | Visok | PR #37 (5d9d0ad), PR #47 (bc786ff), 7453229 |
| 6 | Admin nalog zaštićen samo lozinkom | A07 Identification and Authentication Failures | Visok | PR #49, PR #55 |
| 7 | Podrazumevane lozinke baze u repozitorijumu | A05 Security Misconfiguration | Nizak | PR #32 (3fc88d8), ed0cc23 |

Rizik je procenjen istom tabelom verovatnoća × uticaj kao u delu 1.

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

Strog CSP i SRI nisu pokvarili rad sajta. Google PageSpeed Insights (Lighthouse) daje 100 u svim
kategorijama, uključujući Best Practices, gde se proveravaju i HTTPS, greške u konzoli i bezbedne
biblioteke.

![PageSpeed Insights posle ispravki](slike/pagespeed.png)

*Slika 3. PageSpeed Insights posle ispravki: 100 / 100 / 100 / 100*

Test: `SecurityHeadersTest`.

#### Ranjivost 2: Pogodiv broj porudžbine

**Pre:** broj porudžbine je bio `PO-2026-NNNN`, gde su poslednje 4 cifre nasumične, odnosno samo
10.000 mogućnosti. Gost prati porudžbinu na stranici `/pracenje` sa brojem i emailom. Ko zna email
žrtve, mogao je da proba sve brojeve i vidi ime, adresu i telefon iz porudžbine.

**Ispravka:** broj sada ima 8 nasumičnih znakova iz skupa od 31 znaka bez sličnih slova i cifara
(npr. `PO-2026-K7M2QX9R`), što je oko 8,5 · 10^11 mogućnosti. Praćenje je ograničeno na
20 pokušaja u 15 minuta po IP adresi.

**Posle:** pogađanje novih brojeva nije izvodljivo. Test: `OrderControllerTest` (oblik broja),
`RateLimitFilterTest` (ograničenje).

**Dokaz (ista kupovina na obe verzije):**

```
# Stara verzija: broj ima 4 cifre (10.000 mogucnosti)
[PRE] {"id":1,"number":"PO-2026-6130","status":"CREATED","total":5980.00,"reservationExpiresAt":"2026-12-24T15:25:10.773344029"}
[POST] {"id":1,"number":"PO-2026-2ST3GKJT","status":"CREATED","total":5980.00,"reservationExpiresAt":"2026-12-24T15:25:11.835571865"}
```

**Preostali rizik:** porudžbine napravljene pre ispravke zadržale su stari broj sa 4 cifre. Njih
štiti ograničenje broja pokušaja i to što mora da se zna i email kupca.

#### Ranjivost 3: Token za novu lozinku u logu

**Pre:** kada korisnik zatraži novu lozinku, backend je ceo link sa tokenom upisivao u log
(dok slanje mejla nije bilo urađeno). Ko ima pristup logovima servera (npr. `docker compose logs`)
mogao je da postavi novu lozinku za bilo koji nalog, pa i za admina. U log je upisivan i email admina
pri prvom pokretanju.

**Ispravka:** link se upisuje u log samo u `dev` profilu na lokalnom računaru, na serveru nikad.
Token i email admina se više ne upisuju u log. Link se šalje mejlom.

**Posle:** u logu servera nema tokena. Test: `PasswordServiceLogTest`.

**Dokaz (nova verzija u `prod` profilu, kao na serveru):**

```
# PROD profil (kao na serveru)
/v3/api-docs -> HTTP 404
/swagger-ui/index.html -> HTTP 404
# U logu posle zahteva za novu lozinku (nema tokena, samo Id):
2026-12-24T14:57:02.921Z  INFO 1 --- [backend] [nio-8080-exec-9] f.o.auth.service.PasswordService         : Zatrazena nova lozinka za nalog 1
```

U `dev` profilu (lokalni rad) link se namerno upisuje, pa se vidi razlika:

```
2026-12-24T14:55:54.885Z  INFO 1 --- [backend] [nio-8080-exec-9] f.o.auth.service.PasswordService         : Link za novu lozinku (admin@primer.rs): http://localhost:3000/reset-lozinke?token=Tye2wY6Uev10XqsOvLn69eiK6BhUkPt2a71snsrA_oM
```

#### Ranjivost 4: Server radi sa razvojnim profilom

**Pre:** na serveru je backend radio sa `dev` profilom, kao lokalno. To znači da je link za novu
lozinku išao u log (ranjivost 3) i da su se u bazu na serveru upisivali probni podaci. Uz to bi
backend na serveru uključio i Swagger kada je kasnije dodat (PR #46).

**Ispravka:** u `docker-compose.prod.yml` je postavljen `SPRING_PROFILES_ACTIVE: prod`.
Swagger je dodat posle toga i uključen je samo u `application-dev.yaml`.

**Posle:** na serveru je Swagger isključen, a nginx backendu prosleđuje samo `/api/`. Adrese
`/v3/api-docs` i `/swagger-ui` na sajtu otvaraju React aplikaciju, a ne dokumentaciju.
Test: `SwaggerDisabledTest`.

**Dokaz:** vidi prethodnu ranjivost — u `prod` profilu `/v3/api-docs` i `/swagger-ui` daju 404.

#### Ranjivost 5: Neograničeno pogađanje lozinke

**Pre:** `/api/auth/login` nije imao nikakvo ograničenje, pa je napadač mogao da šalje neograničen
broj pokušaja i pogađa lozinke. Isto je važilo za registraciju, praćenje porudžbine i zahtev za novu lozinku.

**Ispravka:**

- ograničenje po IP adresi za osetljive putanje (prijava 20, registracija 10, porudžbina 10,
  praćenje 20, nova lozinka 10 zahteva u 15 minuta), odgovor 429 sa `Retry-After`
- usporavanje po nalogu: posle 5 pogrešnih lozinki 30 s, pa 1 min, pa 5 min
- isto usporavanje za staru lozinku pri promeni lozinke i brisanju naloga

**Posle:** rade dve odvojene zaštite:

- **po nalogu:** prvih 5 pogrešnih lozinki dobija 401, a 6. pokušaj za isti nalog dobija 429
  („pokušajte ponovo za 30 s“), čak i sa tačnom lozinkom, jer se čekanje proverava pre lozinke
- **po IP adresi:** i kad napadač menja naloge, 21. zahtev za prijavu sa iste adrese u 15 minuta
  dobija 429 sa `Retry-After`

U dokazu ispod svi pokušaji su za isti nalog, pa se vidi prva zaštita (429 od 6. pokušaja).
Test: `RateLimitFilterTest`, `LoginThrottleTest`, `LoginThrottleControllerTest`.

**Dokaz (22 pokušaja sa pogrešnom lozinkom):**

```
# 22 pokusaja prijave sa pogresnom lozinkom, nova verzija
pokusaj 1 -> HTTP 401
pokusaj 2 -> HTTP 401
pokusaj 3 -> HTTP 401
pokusaj 4 -> HTTP 401
pokusaj 5 -> HTTP 401
pokusaj 6 -> HTTP 429
pokusaj 7 -> HTTP 429
pokusaj 8 -> HTTP 429
pokusaj 9 -> HTTP 429
pokusaj 10 -> HTTP 429
pokusaj 11 -> HTTP 429
pokusaj 12 -> HTTP 429
pokusaj 13 -> HTTP 429
pokusaj 14 -> HTTP 429
pokusaj 15 -> HTTP 429
pokusaj 16 -> HTTP 429
pokusaj 17 -> HTTP 429
pokusaj 18 -> HTTP 429
pokusaj 19 -> HTTP 429
pokusaj 20 -> HTTP 429
pokusaj 21 -> HTTP 429
pokusaj 22 -> HTTP 429
# Stara verzija: isti test, nema 429
[staro] pokusaj 1 -> HTTP 401
[staro] pokusaj 2 -> HTTP 401
[staro] pokusaj 3 -> HTTP 401
[staro] pokusaj 4 -> HTTP 401
[staro] pokusaj 5 -> HTTP 401
[staro] pokusaj 6 -> HTTP 401
[staro] pokusaj 7 -> HTTP 401
[staro] pokusaj 8 -> HTTP 401
[staro] pokusaj 9 -> HTTP 401
[staro] pokusaj 10 -> HTTP 401
[staro] pokusaj 11 -> HTTP 401
[staro] pokusaj 12 -> HTTP 401
[staro] pokusaj 13 -> HTTP 401
[staro] pokusaj 14 -> HTTP 401
[staro] pokusaj 15 -> HTTP 401
[staro] pokusaj 16 -> HTTP 401
[staro] pokusaj 17 -> HTTP 401
[staro] pokusaj 18 -> HTTP 401
[staro] pokusaj 19 -> HTTP 401
[staro] pokusaj 20 -> HTTP 401
[staro] pokusaj 21 -> HTTP 401
[staro] pokusaj 22 -> HTTP 401
```

#### Ranjivost 6: Admin nalog zaštićen samo lozinkom

**Pre:** admin je mogao da se prijavi samo lozinkom. Ako bi lozinka procurela, napadač bi imao
pristup korisnicima, ulogama, katalogu i izveštajima.

**Ispravka:** dvofaktorska prijava. Admin skenira QR kod u aplikaciji (npr. Google Authenticator)
i dobija 10 rezervnih kodova. Posle lozinke backend vraća 202 i traži kod. Tajna se u bazi čuva
šifrovana (AES-GCM), rezervni kodovi heširani. Podešavanjem `ADMIN_2FA_REQUIRED=true` admin bez
uključene 2FA ne može da koristi admin funkcije.

**Posle:** kad admin uključi 2FA, sama lozinka nije dovoljna: potreban je kod iz aplikacije ili
rezervni kod. Test: `TwoFactorLoginTest`,
`AdminTwoFactorControllerTest`, `TwoFactorRequiredTest`, `TotpSecretCipherTest`.

**Dokaz (2FA uključena za admina):**

```
# 2FA je ukljucena za admina (prod profil).
## Prijava samo lozinkom (tacna lozinka):
POST /api/auth/login -> HTTP 202
telo: {"twoFactorRequired":true}
## Admin funkcija pre unosa koda:
GET /api/admin/users -> HTTP 401
## Drugi korak sa tacnim kodom iz aplikacije:
POST /api/auth/login/2fa -> HTTP 200
## Sada admin funkcija radi:
GET /api/admin/users -> HTTP 200
```

#### Ranjivost 7: Podrazumevane lozinke baze u repozitorijumu

**Pre:** skripta `db/init/01-db-users.sql` pravila je korisnike baze sa probnim lozinkama
`change_me_migrator` i `change_me_app`, a ista lozinka je kasnije bila i u skripti
`db/test/check_rules.sh`. To nisu bile lozinke sa servera, ali je postojao rizik da se baza pokrene
sa tim lozinkama ako ih niko ne promeni. Tada bi ih znao svako ko vidi repozitorijum.
`docker-compose.yml` je od početka čitao lozinke iz `.env`.

**Ispravka:** sve lozinke se čitaju iz `.env`, koji nije u git-u (u repozitorijumu je samo
`.env.example` sa praznim vrednostima). Skripta koristi promenljivu `MYSQL_PWD`.
Na serveru se koriste lozinke koje nikad nisu bile u repozitorijumu.

**Posle:** u trenutnoj verziji repozitorijuma nema lozinki ni ključeva, a bez lozinke u `.env`
baza se ne može pokrenuti. Probne lozinke su i dalje u istoriji git-a, zato se ne smeju koristiti.

**Dokaz (git istorija):**

```
# Stara verzija (db/init/01-db-users.sql, pre #32): probne lozinke upisane u skriptu
CREATE USER IF NOT EXISTS 'shop_migrator'@'%' IDENTIFIED BY 'change_me_migrator';
CREATE USER IF NOT EXISTS 'shop_app'@'%' IDENTIFIED BY 'change_me_app';

# Nova verzija (#32): lozinke se citaju iz .env, u init skripti ih vise nema
11:CREATE USER IF NOT EXISTS $(sql_quote "$DB_MIGRATION_USER")@'%' IDENTIFIED BY $(sql_quote "$DB_MIGRATION_PASSWORD");
14:CREATE USER IF NOT EXISTS $(sql_quote "$DB_APP_USER")@'%' IDENTIFIED BY $(sql_quote "$DB_APP_PASSWORD");

# Skripta za proveru pravila pre ed0cc23 je imala zakucanu lozinku:
10:  out=$(docker exec "$CONTAINER" mariadb -ushop_app -pchange_me_app onlineshop -N -e "$3" 2>&1); rc=$?
# posle (ed0cc23): koristi MYSQL_PWD iz okruzenja
3:export MYSQL_PWD=${DB_APP_PASSWORD:?Postavite DB_APP_PASSWORD}
6:  out=$(docker exec -e MYSQL_PWD "$CONTAINER" mariadb -ushop_app onlineshop -N -e "$3" 2>&1); rc=$?
```

### 2.4 Ponovno testiranje posle ispravki

| # | Šta je provereno | Očekivano | Rezultat |
|---|---|---|---|
| 1 | Observatory skeniranje servera | bez `'unsafe-inline'`, sva zaglavlja prisutna | 155/100, A+ ✔ |
| 2 | Nova porudžbina | broj sa 8 nasumičnih znakova | `PO-2026-2ST3GKJT` ✔ |
| 3 | Zahtev za novu lozinku u `prod` profilu | u logu nema tokena | u logu samo ID naloga ✔ |
| 4 | `/v3/api-docs` i `/swagger-ui` u `prod` profilu | nisu dostupni | 404 na backendu, 401 preko `/api` ✔ |
| 5 | 22 prijave sa pogrešnom lozinkom | 429 posle 5. pokušaja | 429 od 6. pokušaja ✔ |
| 6 | Prijava admina sa uključenom 2FA samo lozinkom | admin funkcije nedostupne | 202, pa `/api/admin/users` 401 ✔ |
| 7 | Pretraga repozitorijuma i `.env.example` | nema lozinki ni ključeva | nema ✔ |

---

## Korišćenje AI alata

Pri pisanju dela koda i ovog izveštaja korišćen je AI asistent (Claude) za predloge i proveru.
Sve izmene su pregledane, testirane i objašnjene od strane člana tima koji ih je predao.
