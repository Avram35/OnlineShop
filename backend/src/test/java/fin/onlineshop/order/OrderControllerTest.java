package fin.onlineshop.order;

import com.jayway.jsonpath.JsonPath;
import fin.onlineshop.TestcontainersConfiguration;
import fin.onlineshop.order.service.OrderService;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.matchesPattern;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// Potvrda kupovine, pregled i pracenje, otkazivanje, istek rezervacije.
// Bez @Transactional: dve istovremene kupovine moraju zaista da idu u dve transakcije.
// Posle svakog testa: sve neplacene porudzbine se zatvaraju i rezervacije brisu, da ostali testovi vide probne zalihe.
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class OrderControllerTest {

    @Autowired
    MockMvc mvc;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    OrderService orderService;

    @AfterEach
    void releaseEverything()
    {
        jdbc.update("UPDATE CustomerOrder SET Status = 'CANCELLED' WHERE Status = 'CREATED'");
        jdbc.update("UPDATE Stock SET Reserved = 0");
    }

    private static MockHttpServletRequestBuilder json(MockHttpServletRequestBuilder request, String body)
    {
        return request.with(csrf()).contentType(MediaType.APPLICATION_JSON).content(body);
    }

    private static String newEmail()
    {
        return "gost-" + UUID.randomUUID() + "@test.rs";
    }

    private static String checkoutJson(String email)
    {
        String emailPart = email == null ? "" : ",\"email\":\"" + email + "\"";
        return "{\"recipientName\":\"Petar Petrović\",\"phone\":\"064 123-4567\",\"address\":\"Kneza Miloša 10, Kragujevac\"" + emailPart + "}";
    }

    // gost napuni korpu; vraca kolacic korpe
    private Cookie guestCart(long... productAndQuantity) throws Exception
    {
        Cookie cookie = null;
        for (int i = 0; i < productAndQuantity.length; i += 2)
        {
            var request = json(post("/api/cart/items"), "{\"productId\":" + productAndQuantity[i] + ",\"quantity\":" + productAndQuantity[i + 1] + "}");
            if (cookie != null)
            {
                request.cookie(cookie);
            }
            MvcResult result = mvc.perform(request).andExpect(status().isOk()).andReturn();
            if (cookie == null)
            {
                cookie = result.getResponse().getCookie("CART_TOKEN");
            }
        }
        return cookie;
    }

    private record Placed(long id, String number, MockHttpSession session) { }

    // gost potvrdi kupovinu; vraca porudzbinu i sesiju u kojoj je napravljena
    private Placed guestOrder(String email, long... productAndQuantity) throws Exception
    {
        Cookie cookie = guestCart(productAndQuantity);
        MvcResult result = mvc.perform(json(post("/api/orders"), checkoutJson(email)).cookie(cookie))
                .andExpect(status().isCreated())
                .andReturn();
        String body = result.getResponse().getContentAsString();
        return new Placed(((Number) JsonPath.read(body, "$.id")).longValue(), JsonPath.read(body, "$.number"),
                (MockHttpSession) result.getRequest().getSession(false));
    }

    private MockHttpSession registeredCustomer() throws Exception
    {
        String body = """
                {"firstName":"Ana","lastName":"Anić","email":"kupac-%s@test.rs","password":"dugackaLozinka1"}
                """.formatted(UUID.randomUUID());
        return (MockHttpSession) mvc.perform(json(post("/api/auth/register"), body))
                .andExpect(status().isCreated())
                .andReturn().getRequest().getSession(false);
    }

    private int available(long productId) throws Exception
    {
        String body = mvc.perform(get("/api/catalog/products/" + productId)).andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.available");
    }

    // Glavni tok: rezervacija, broj PO-YYYY-NNNN, iznosi sa servera, prazna korpa, istorija
    @Test
    void guestCheckout() throws Exception
    {
        Cookie cookie = guestCart(14, 2); // JBL Tune 520BT, 5990, na stanju 25

        // cena i ukupno iz zahteva se ignorisu (POR-05)
        String body = checkoutJson(newEmail()).replace("}", ",\"total\":1,\"subtotal\":1,\"status\":\"DELIVERED\"}");
        MvcResult result = mvc.perform(json(post("/api/orders"), body).cookie(cookie))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.number", matchesPattern("^PO-" + LocalDateTime.now().getYear() + "-[0-9]{4}$")))
                .andExpect(jsonPath("$.status").value("CREATED"))
                .andExpect(jsonPath("$.total").value(12470.0))
                .andReturn();
        String created = result.getResponse().getContentAsString();
        long id = ((Number) JsonPath.read(created, "$.id")).longValue();
        LocalDateTime expires = LocalDateTime.parse(JsonPath.read(created, "$.reservationExpiresAt"));
        assertThat(expires).isBetween(LocalDateTime.now().plusMinutes(29), LocalDateTime.now().plusMinutes(31));
        MockHttpSession session = (MockHttpSession) result.getRequest().getSession(false);

        // roba je rezervisana, korpa prazna
        assertThat(available(14)).isEqualTo(23);
        mvc.perform(get("/api/cart").cookie(cookie))
                .andExpect(jsonPath("$.items", hasSize(0)));

        // gost vidi svoju porudzbinu u istoj sesiji
        mvc.perform(get("/api/orders/" + id).session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.recipientName").value("Petar Petrović"))
                .andExpect(jsonPath("$.items[0].name").value("JBL Tune 520BT"))
                .andExpect(jsonPath("$.items[0].price").value(5990.0))
                .andExpect(jsonPath("$.items[0].quantity").value(2))
                .andExpect(jsonPath("$.subtotal").value(11980.0))
                .andExpect(jsonPath("$.shippingFee").value(490.0))
                .andExpect(jsonPath("$.shipment").doesNotExist())
                .andExpect(jsonPath("$.history[0].fromStatus").doesNotExist())
                .andExpect(jsonPath("$.history[0].toStatus").value("CREATED"));
    }

    // Kasnija promena cene ne menja staru porudzbinu
    @Test
    void orderKeepsPriceFromTimeOfPurchase() throws Exception
    {
        Placed order = guestOrder(newEmail(), 16, 1);  // Logitech MX Master 3S, 13990
        try
        {
            jdbc.update("UPDATE Product SET Price = 99990, Name = 'Promenjeno' WHERE Id = 16");
            mvc.perform(get("/api/orders/" + order.id()).session(order.session()))
                    .andExpect(jsonPath("$.items[0].name").value("Logitech MX Master 3S"))
                    .andExpect(jsonPath("$.items[0].price").value(13990.0))
                    .andExpect(jsonPath("$.total").value(14480.0));
        }
        finally
        {
            jdbc.update("UPDATE Product SET Price = 13990.00, Name = 'Logitech MX Master 3S' WHERE Id = 16");
        }
    }

    // kad neke robe nema, 409 sa spiskom i NISTA se ne upisuje (ni rezervacija za ostale stavke)
    @Test
    void notEnoughStockWritesNothing() throws Exception
    {
        String email = newEmail();
        Cookie cookie = guestCart(3, 2, 4, 2);   // iPhone 128 (6 kom.) i iPhone 256 (2 kom.)
        try
        {
            jdbc.update("UPDATE Stock SET Quantity = 1 WHERE ProductId = 4");

            mvc.perform(json(post("/api/orders"), checkoutJson(email)).cookie(cookie))
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.message").value("Nema dovoljno robe!"))
                    .andExpect(jsonPath("$.unavailable[*].productId", contains(4)))
                    .andExpect(jsonPath("$.unavailable[0].name").value("iPhone 15 256 GB"))
                    .andExpect(jsonPath("$.unavailable[0].available").value(1));

            assertThat(available(3)).isEqualTo(6); // rezervacija za iPhone 128 je ponistena
            assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM CustomerOrder WHERE CustomerEmail = ?", Integer.class, email)).isZero();
            mvc.perform(get("/api/cart").cookie(cookie))
                    .andExpect(jsonPath("$.items", hasSize(2)));  // korpa je ostala
        }
        finally
        {
            jdbc.update("UPDATE Stock SET Quantity = 2 WHERE ProductId = 4");
        }
    }

    // dva istovremena zahteva za poslednje komade, prolazi samo jedan
    @Test
    void twoBuyersSameLastItemsOnlyOneWins() throws Exception
    {
        Cookie first = guestCart(4, 2);                                    // oba hoce oba poslednja komada
        Cookie second = guestCart(4, 2);
        CountDownLatch start = new CountDownLatch(1);

        ExecutorService pool = Executors.newFixedThreadPool(2);
        List<Future<Integer>> results = new ArrayList<>();
        for (Cookie cookie : List.of(first, second))
        {
            results.add(pool.submit(() -> {
                start.await();
                return mvc.perform(json(post("/api/orders"), checkoutJson(newEmail())).cookie(cookie))
                        .andReturn().getResponse().getStatus();
            }));
        }
        start.countDown();
        List<Integer> statuses = new ArrayList<>();
        for (Future<Integer> f : results)
        {
            statuses.add(f.get());
        }
        pool.shutdown();

        assertThat(statuses).containsExactlyInAnyOrder(201, 409);
        assertThat(available(4)).isZero();
        assertThat(jdbc.queryForObject("SELECT Reserved FROM Stock WHERE ProductId = 4", Integer.class)).isEqualTo(2);
    }

    @Test
    void invalidCheckoutIs400() throws Exception
    {
        Cookie cookie = guestCart(14, 1);

        // gost mora da posalje email
        mvc.perform(json(post("/api/orders"), checkoutJson(null)).cookie(cookie))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.email").value("Unesite email!"));

        mvc.perform(json(post("/api/orders"), "{\"recipientName\":\" a \",\"phone\":\"abc\",\"address\":\"\",\"email\":\"nije-email\"}").cookie(cookie))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.phone").exists())
                .andExpect(jsonPath("$.fields.address").value("Unesite adresu!"))
                .andExpect(jsonPath("$.fields.email").value("Neispravan email!"));

        // ime od jednog slova posle uklanjanja razmaka
        mvc.perform(json(post("/api/orders"), checkoutJson(newEmail()).replace("Petar Petrović", "  P  ")).cookie(cookie))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.recipientName").exists());

        // prazna korpa
        mvc.perform(json(post("/api/orders"), checkoutJson(newEmail())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Korpa je prazna!"));

        // bez CSRF tokena
        mvc.perform(post("/api/orders").cookie(cookie).contentType(MediaType.APPLICATION_JSON).content(checkoutJson(newEmail())))
                .andExpect(status().isForbidden());
    }

    // Kupac: email naloga, lista "moje porudzbine", i niko drugi ne vidi njegovu porudzbinu (IDOR)
    @Test
    void customerOrdersAndIdor() throws Exception
    {
        MockHttpSession customer = registeredCustomer();
        mvc.perform(json(post("/api/cart/items"), "{\"productId\":17,\"quantity\":3}").session(customer));
        MvcResult result = mvc.perform(json(post("/api/orders"), checkoutJson("drugi@test.rs")).session(customer))
                .andExpect(status().isCreated())
                .andReturn();
        long id = ((Number) JsonPath.read(result.getResponse().getContentAsString(), "$.id")).longValue();

        mvc.perform(get("/api/orders/" + id).session(customer))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email", matchesPattern("^kupac-.*@test\\.rs$")));   // email naloga, ne iz zahteva

        mvc.perform(get("/api/orders").session(customer))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[*].id", contains((int) id)))
                .andExpect(jsonPath("$.totalItems").value(1));

        // drugi kupac, gost i gost sa svojom porudzbinom: 404, isto kao nepostojeca
        MockHttpSession other = registeredCustomer();
        mvc.perform(get("/api/orders/" + id).session(other))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Porudžbina ne postoji!"));
        mvc.perform(post("/api/orders/" + id + "/cancel").with(csrf()).session(other))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/orders/" + id))
                .andExpect(status().isNotFound());
        Placed guest = guestOrder(newEmail(), 14, 1);
        mvc.perform(get("/api/orders/" + id).session(guest.session()))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/orders/99999999").session(customer))
                .andExpect(status().isNotFound());

        // lista je samo za prijavljene
        mvc.perform(get("/api/orders"))
                .andExpect(status().isUnauthorized());
        mvc.perform(get("/api/orders").session(other))
                .andExpect(jsonPath("$.totalItems").value(0));
    }

    // gost pronalazi porudzbinu brojem i emailom, iz nove sesije (drugi uredjaj)
    @Test
    void guestTracksByNumberAndEmail() throws Exception
    {
        String email = newEmail();
        Placed order = guestOrder(email, 14, 1);

        // pogresan email ili broj: ista poruka
        mvc.perform(json(post("/api/orders/track"), "{\"number\":\"" + order.number() + "\",\"email\":\"neko@drugi.rs\"}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Porudžbina nije pronađena. Proverite broj i email!"));
        mvc.perform(json(post("/api/orders/track"), "{\"number\":\"PO-1999-0000\",\"email\":\"" + email + "\"}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Porudžbina nije pronađena. Proverite broj i email!"));

        // tacno (velika/mala slova u emailu i broju nisu bitna); sesija posle toga sme i da je otkaze
        MvcResult tracked = mvc.perform(json(post("/api/orders/track"), "{\"number\":\"" + order.number().toLowerCase() + "\",\"email\":\"" + email.toUpperCase() + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value((int) order.id()))
                .andExpect(jsonPath("$.status").value("CREATED"))
                .andReturn();
        MockHttpSession otherDevice = (MockHttpSession) tracked.getRequest().getSession(false);
        mvc.perform(post("/api/orders/" + order.id() + "/cancel").with(csrf()).session(otherDevice))
                .andExpect(status().isOk());

        // porudzbina kupca sa nalogom se ne prati ovako (kupac se prijavi)
        MockHttpSession customer = registeredCustomer();
        mvc.perform(json(post("/api/cart/items"), "{\"productId\":17,\"quantity\":1}").session(customer));
        String created = mvc.perform(json(post("/api/orders"), checkoutJson(null)).session(customer)).andReturn().getResponse().getContentAsString();
        String detail = mvc.perform(get("/api/orders/" + JsonPath.read(created, "$.id")).session(customer)).andReturn().getResponse().getContentAsString();
        mvc.perform(json(post("/api/orders/track"), "{\"number\":\"" + JsonPath.read(created, "$.number") + "\",\"email\":\"" + JsonPath.read(detail, "$.email") + "\"}"))
                .andExpect(status().isNotFound());
    }

    // otkazivanje vraca robu i upisuje se u istoriju; samo dok je CREATED
    @Test
    void cancelReleasesStock() throws Exception
    {
        Placed order = guestOrder(newEmail(), 15, 3);                      // JBL Flip 6, na stanju 11
        assertThat(available(15)).isEqualTo(8);

        mvc.perform(post("/api/orders/" + order.id() + "/cancel").with(csrf()).session(order.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"))
                .andExpect(jsonPath("$.history[*].toStatus", contains("CREATED", "CANCELLED")));
        assertThat(available(15)).isEqualTo(11);

        mvc.perform(post("/api/orders/" + order.id() + "/cancel").with(csrf()).session(order.session()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Porudžbina može da se otkaže samo dok čeka plaćanje!"));
        assertThat(available(15)).isEqualTo(11);                           // roba nije vracena dvaput
    }

    // posle 30 minuta bez uplate porudzbina je CANCELLED, a roba se vratila
    @Test
    void expiredReservationIsCancelled() throws Exception
    {
        Placed order = guestOrder(newEmail(), 18, 4);                      // Anker punjac, na stanju 30
        assertThat(available(18)).isEqualTo(26);

        jdbc.update("UPDATE CustomerOrder SET ReservationExpiresAt = NOW() - INTERVAL 1 MINUTE WHERE Id = ?", order.id());
        assertThat(orderService.cancelExpiredReservations()).isGreaterThanOrEqualTo(1);

        mvc.perform(get("/api/orders/" + order.id()).session(order.session()))
                .andExpect(jsonPath("$.status").value("CANCELLED"))
                .andExpect(jsonPath("$.history[*].toStatus", contains("CREATED", "CANCELLED")));
        assertThat(available(18)).isEqualTo(30);
        assertThat(jdbc.queryForObject("SELECT ChangedById IS NULL FROM OrderStatusHistory WHERE CustomerOrderId = ? AND ToStatus = 'CANCELLED'", Boolean.class, order.id())).isTrue();

        // drugi prolaz ne dira vec otkazanu
        orderService.cancelExpiredReservations();
        assertThat(available(18)).isEqualTo(30);
    }

    // pretnja 15: najvise 3 neplacene porudzbine po kupcu / email-u gosta
    @Test
    void tooManyOpenOrders() throws Exception
    {
        String email = newEmail();
        for (int i = 0; i < 3; i++)
        {
            guestOrder(email, 17, 1);
        }
        Cookie cookie = guestCart(17, 1);
        mvc.perform(json(post("/api/orders"), checkoutJson(email)).cookie(cookie))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Imate previše neplaćenih porudžbina! Platite ili otkažite neku od njih."));
    }
}
