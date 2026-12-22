function PrivacyPage() {
  return (
    <div className="max-w-2xl mx-auto py-8 flex flex-col gap-6 text-sm">
      <h1 className="text-2xl font-bold">Privatnost i lični podaci</h1>

      <section>
        <h2 className="font-semibold text-base mb-2">Koje podatke čuvamo</h2>
        <ul className="list-disc pl-5 flex flex-col gap-1">
          <li>Pri registraciji: ime, prezime, email i lozinku (lozinka se čuva samo kao heš, ne može se pročitati).</li>
          <li>Pri poručivanju: ime i prezime primaoca, telefon, adresu za dostavu i email (za kupce bez naloga).</li>
          <li>Istoriju porudžbina, plaćanja i povraćaja.</li>
          <li>
            Evidenciju prijava i važnih promena na nalogu (uspešne i neuspešne prijave, promena lozinke, uključivanje
            dvofaktorske prijave), zajedno sa IP adresom. Ovi podaci se čuvaju najviše godinu dana, a zatim se
            automatski brišu.
          </li>
          <li>Podatke sa kartice ne čuvamo, oni idu direktno platnom provajderu.</li>
        </ul>
      </section>

      <section>
        <h2 className="font-semibold text-base mb-2">Zašto ih čuvamo</h2>
        <p>Podatke koristimo samo da bismo obradili porudžbinu, isporučili robu i omogućili povraćaj. Ne prodajemo ih i ne dajemo trećim licima.</p>
      </section>

      <section>
        <h2 className="font-semibold text-base mb-2">Ko ima pristup</h2>
        <p>Podatke o porudžbini vide moderatori koji je obrađuju i administratori prodavnice.</p>
      </section>

      <section>
        <h2 className="font-semibold text-base mb-2">Kolačići</h2>
        <ul className="list-disc pl-5 flex flex-col gap-1">
          <li>JSESSIONID: sesija prijavljenog korisnika.</li>
          <li>XSRF-TOKEN: zaštita od lažnih zahteva (CSRF).</li>
          <li>CART_TOKEN: korpa za kupce bez naloga.</li>
          <li>
            KNOWN_DEVICE_...: bezbednost, prepoznaje pregledač u kom ste se već prijavili, da vas tuđi pogrešni pokušaji
            prijave ne bi usporili. Važi 90 dana.
          </li>
        </ul>
        <p className="mt-2">Ne koristimo kolačiće za reklame ni praćenje.</p>
      </section>

      <section>
        <h2 className="font-semibold text-base mb-2">Vaša prava</h2>
        <p>Imate pravo da zatražite uvid u svoje podatke i njihovu izmenu.</p>
        <p className="mt-2">
          Kupac može sam da obriše nalog u meniju naloga, opcija Brisanje naloga. Tada se brišu ime, email, adresa i
          telefon, a porudžbine ostaju bez ličnih podataka, jer su potrebne za knjigovodstvo. Nalog ne može da se obriše
          dok je neka porudžbina ili povraćaj u toku.
        </p>
      </section>
    </div>
  )
}

export default PrivacyPage
