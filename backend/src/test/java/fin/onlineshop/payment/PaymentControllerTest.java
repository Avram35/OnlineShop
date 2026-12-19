package fin.onlineshop.payment;

import com.jayway.jsonpath.JsonPath;
import com.sun.net.httpserver.HttpServer;
import fin.onlineshop.TestcontainersConfiguration;
import fin.onlineshop.order.service.OrderService;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// Placanje (UC-02, PLA-01 do PLA-04) protiv laznog provajdera koji test sam pokrece (pravi HTTP, isti JSON).
// Kartice u testu:
//   4111 1111 1111 1111 -> odobreno          4000 0000 0000 0002 -> odbijeno (nedovoljno sredstava)
//   5555 5555 5555 4444 -> odobreno, ali uvek ista oznaka transakcije "tx_SAME" (PLA-04)
//   4012 8888 8888 1881 -> provajder vrati 500 (ne radi)
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class PaymentControllerTest {

    private static final HttpServer PROVIDER = fakeProvider();
    private static volatile String lastProviderRequest;

    @DynamicPropertySource
    static void providerUrl(DynamicPropertyRegistry registry)
    {
        registry.add("shop.payment-provider.url", () -> "http://localhost:" + PROVIDER.getAddress().getPort());
    }

    @AfterAll
    static void stopProvider()
    {
        PROVIDER.stop(0);
    }

    private static HttpServer fakeProvider()
    {
        try
        {
            HttpServer server = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
            server.createContext("/payments", exchange -> {
                String body = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
                lastProviderRequest = body;
                String card = JsonPath.read(body, "$.cardNumber");
                String tx = "tx_" + UUID.randomUUID().toString().replace("-", "");
                int status = 200;
                String answer = switch (card)
                {
                    case "4000000000000002" -> "{\"transactionId\":\"" + tx + "\",\"status\":\"DECLINED\",\"reason\":\"nedovoljno sredstava\"}";
                    case "5555555555554444" -> "{\"transactionId\":\"tx_SAME\",\"status\":\"APPROVED\"}";
                    case "4012888888881881" -> { status = 500; yield "{}"; }
                    default -> "{\"transactionId\":\"" + tx + "\",\"status\":\"APPROVED\"}";
                };
                byte[] bytes = answer.getBytes(StandardCharsets.UTF_8);
                exchange.getResponseHeaders().set("Content-Type", "application/json");
                exchange.sendResponseHeaders(status, bytes.length);
                try (OutputStream out = exchange.getResponseBody())
                {
                    out.write(bytes);
                }
            });
            server.start();
            return server;
        }
        catch (IOException e)
        {
            throw new IllegalStateException(e);
        }
    }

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

    private static String card(String number)
    {
        return "{\"method\":\"CARD\",\"card\":{\"number\":\"" + number + "\",\"holderName\":\"Petar Petrović\",\"expiryMonth\":12,\"expiryYear\":2030,\"cvc\":\"123\"}}";
    }

    private record Placed(long id, MockHttpSession session) { }

    // gost napuni korpu i potvrdi kupovinu; JBL Tune 520BT (14) x2 = 11 980 + 490 = 12 470
    private Placed guestOrder() throws Exception
    {
        MvcResult added = mvc.perform(json(post("/api/cart/items"), "{\"productId\":14,\"quantity\":2}")).andReturn();
        Cookie cookie = added.getResponse().getCookie("CART_TOKEN");
        String checkout = "{\"recipientName\":\"Petar Petrović\",\"phone\":\"0641234567\",\"address\":\"Kneza Miloša 10\",\"email\":\"gost-" + UUID.randomUUID() + "@test.rs\"}";
        MvcResult result = mvc.perform(json(post("/api/orders"), checkout).cookie(cookie))
                .andExpect(status().isCreated())
                .andReturn();
        return new Placed(((Number) JsonPath.read(result.getResponse().getContentAsString(), "$.id")).longValue(),
                (MockHttpSession) result.getRequest().getSession(false));
    }

    private MockHttpServletRequestBuilder pay(Placed order, String body)
    {
        return json(post("/api/orders/" + order.id() + "/payment"), body).session(order.session());
    }

    // PLA-01: kartica odobrena -> PROCESSING; iznos ide sa servera, kartica se ne cuva; roba ostaje rezervisana do otpreme
    @Test
    void cardPaymentMovesOrderToProcessing() throws Exception
    {
        Placed order = guestOrder();

        mvc.perform(pay(order, card("4111 1111 1111 1111").replace("{\"method\"", "{\"amount\":1,\"method\"")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PROCESSING"))
                .andExpect(jsonPath("$.total").value(12470.0))
                .andExpect(jsonPath("$.history[*].toStatus", contains("CREATED", "PROCESSING")));

        // provajderu je otisao iznos iz porudzbine (ne 1 iz zahteva) i broj bez razmaka
        assertThat(lastProviderRequest).contains("\"amount\":12470.00");
        assertThat((String) JsonPath.read(lastProviderRequest, "$.cardNumber")).isEqualTo("4111111111111111");

        // u bazi: uspesno placanje sa oznakom transakcije, bez podataka o kartici
        var row = jdbc.queryForMap("SELECT * FROM Payment WHERE CustomerOrderId = ?", order.id());
        assertThat(row.get("Successful")).isEqualTo(true);
        assertThat(row.get("Method")).isEqualTo("CARD");
        assertThat((String) row.get("TransactionId")).startsWith("tx_");
        assertThat(row.values().toString()).doesNotContain("4111");

        // placena porudzbina se ne otkazuje kad istekne rok za placanje
        jdbc.update("UPDATE CustomerOrder SET ReservationExpiresAt = NOW() - INTERVAL 1 MINUTE WHERE Id = ?", order.id());
        orderService.cancelExpiredReservations();
        mvc.perform(get("/api/orders/" + order.id()).session(order.session()))
                .andExpect(jsonPath("$.status").value("PROCESSING"));
        assertThat(jdbc.queryForObject("SELECT Reserved FROM Stock WHERE ProductId = 14", Integer.class)).isEqualTo(2);
    }

    // PLA-03 / MVP 9: odbijeno placanje ostavlja CREATED; ponovni pokusaj uspeva
    @Test
    void declinedPaymentCanBeRetried() throws Exception
    {
        Placed order = guestOrder();

        mvc.perform(pay(order, card("4000000000000002")))
                .andExpect(status().isPaymentRequired())
                .andExpect(jsonPath("$.message").value(containsString("nedovoljno sredstava")));
        mvc.perform(get("/api/orders/" + order.id()).session(order.session()))
                .andExpect(jsonPath("$.status").value("CREATED"));
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM Payment WHERE CustomerOrderId = ? AND Successful = FALSE", Integer.class, order.id())).isEqualTo(1);

        mvc.perform(pay(order, card("4111111111111111")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PROCESSING"));
    }

    // PLA-04 / MVP 9: ista oznaka transakcije drugi put ne menja nista
    @Test
    void sameTransactionIsProcessedOnlyOnce() throws Exception
    {
        Placed first = guestOrder();
        Placed second = guestOrder();

        mvc.perform(pay(first, card("5555555555554444")))
                .andExpect(status().isOk());
        mvc.perform(pay(second, card("5555555555554444")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Ova transakcija je već obrađena!"));

        mvc.perform(get("/api/orders/" + second.id()).session(second.session()))
                .andExpect(jsonPath("$.status").value("CREATED"));
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM Payment WHERE TransactionId = 'tx_SAME'", Integer.class)).isEqualTo(1);
    }

    // PLA-02: pouzece -> odmah u obradu, uplata se upisuje tek kad kurir naplati
    @Test
    void cashOnDeliveryGoesStraightToProcessing() throws Exception
    {
        Placed order = guestOrder();

        mvc.perform(pay(order, "{\"method\":\"CASH_ON_DELIVERY\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PROCESSING"));
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM Payment WHERE CustomerOrderId = ?", Integer.class, order.id())).isZero();
    }

    @Test
    void onlyWaitingOrdersCanBePaid() throws Exception
    {
        // vec placena (dupli klik)
        Placed paid = guestOrder();
        mvc.perform(pay(paid, "{\"method\":\"CASH_ON_DELIVERY\"}")).andExpect(status().isOk());
        mvc.perform(pay(paid, card("4111111111111111")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Porudžbina je već plaćena!"));

        // otkazana
        Placed cancelled = guestOrder();
        mvc.perform(post("/api/orders/" + cancelled.id() + "/cancel").with(csrf()).session(cancelled.session()));
        mvc.perform(pay(cancelled, card("4111111111111111")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Porudžbina je otkazana i ne može da se plati!"));

        // rok istekao, a zakazani posao je jos nije otkazao
        Placed expired = guestOrder();
        jdbc.update("UPDATE CustomerOrder SET ReservationExpiresAt = NOW() - INTERVAL 1 MINUTE WHERE Id = ?", expired.id());
        mvc.perform(pay(expired, card("4111111111111111")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Rok za plaćanje je istekao! Roba više nije rezervisana."));
    }

    // provajder ne radi: 503, pokusaj se belezi, porudzbina ceka
    @Test
    void providerDownIs503() throws Exception
    {
        Placed order = guestOrder();

        mvc.perform(pay(order, card("4012888888881881")))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.message").value("Plaćanje trenutno nije moguće. Pokušajte ponovo za par minuta!"));
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM Payment WHERE CustomerOrderId = ? AND Successful = FALSE AND TransactionId IS NULL", Integer.class, order.id())).isEqualTo(1);
        mvc.perform(get("/api/orders/" + order.id()).session(order.session()))
                .andExpect(jsonPath("$.status").value("CREATED"));
    }

    @Test
    void invalidPaymentRequestIs400() throws Exception
    {
        Placed order = guestOrder();

        mvc.perform(pay(order, "{\"method\":\"CARD\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.card").value("Unesite podatke o kartici!"));
        mvc.perform(pay(order, card("4111111111111111").replace("\"123\"", "\"12\"")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields['card.cvc']").value("CVC ima 3 ili 4 cifre!"));
        mvc.perform(pay(order, card("4111-1111-abcd")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields['card.number']").exists());
        mvc.perform(pay(order, "{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.method").exists());
        mvc.perform(pay(order, "{\"method\":\"BITCOIN\"}"))
                .andExpect(status().isBadRequest());

        // bez CSRF tokena
        mvc.perform(post("/api/orders/" + order.id() + "/payment").session(order.session()).contentType(MediaType.APPLICATION_JSON).content(card("4111111111111111")))
                .andExpect(status().isForbidden());

        // nista od ovoga nije stiglo do placanja
        mvc.perform(get("/api/orders/" + order.id()).session(order.session()))
                .andExpect(jsonPath("$.status").value("CREATED"));
    }

    // IDOR: niko ne moze da plati (ili sazna da postoji) tudju porudzbinu
    @Test
    void cannotPaySomeoneElsesOrder() throws Exception
    {
        Placed victim = guestOrder();
        Placed attacker = guestOrder();

        mvc.perform(json(post("/api/orders/" + victim.id() + "/payment"), "{\"method\":\"CASH_ON_DELIVERY\"}").session(attacker.session()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Porudžbina ne postoji!"));
        mvc.perform(json(post("/api/orders/" + victim.id() + "/payment"), "{\"method\":\"CASH_ON_DELIVERY\"}"))
                .andExpect(status().isNotFound());

        mvc.perform(get("/api/orders/" + victim.id()).session(victim.session()))
                .andExpect(jsonPath("$.status").value("CREATED"));
    }

    // probanje ukradenih kartica: posle 5 odbijenih pokusaja, kartica se vise ne prihvata za tu porudzbinu
    @Test
    void tooManyFailedAttempts() throws Exception
    {
        Placed order = guestOrder();
        for (int i = 0; i < 5; i++)
        {
            mvc.perform(pay(order, card("4000000000000002"))).andExpect(status().isPaymentRequired());
        }
        mvc.perform(pay(order, card("4111111111111111")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Previše neuspešnih pokušaja plaćanja! Izaberite pouzeće ili napravite novu porudžbinu."));

        // pouzece i dalje moze
        mvc.perform(pay(order, "{\"method\":\"CASH_ON_DELIVERY\"}"))
                .andExpect(status().isOk());
    }
}
