package fin.onlineshop.shipping;

import com.jayway.jsonpath.JsonPath;
import fin.onlineshop.TestcontainersConfiguration;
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

import java.math.BigDecimal;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasItem;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// Otprema i isporuka, upis pouzeca, povracaj i refundacija.
// Moderator i admin su pravi nalozi (registracija + uloga u bazi + prijava), da istorija zna ko je menjao.
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class ShippingControllerTest {

    // probne zalihe iz V100, da se posle svakog testa vrate
    private static final int[][] SEED_STOCK = {{1, 12}, {2, 3}, {3, 6}, {4, 2}, {5, 20}, {6, 8}, {7, 5}, {8, 4}, {9, 3}, {10, 7},
            {11, 5}, {12, 0}, {13, 9}, {14, 25}, {15, 11}, {16, 14}, {17, 40}, {18, 30}, {19, 0}};

    @Autowired
    MockMvc mvc;

    @Autowired
    JdbcTemplate jdbc;

    @AfterEach
    void restoreStock()
    {
        jdbc.update("UPDATE CustomerOrder SET Status = 'CANCELLED' WHERE Status = 'CREATED'");
        for (int[] row : SEED_STOCK)
        {
            jdbc.update("UPDATE Stock SET Quantity = ?, Reserved = 0 WHERE ProductId = ?", row[1], row[0]);
        }
    }

    // ---------- pomocno ----------

    private static MockHttpServletRequestBuilder json(MockHttpServletRequestBuilder request, String body)
    {
        return request.with(csrf()).contentType(MediaType.APPLICATION_JSON).content(body);
    }

    // nalog sa ulogom: registracija, uloga u bazi, pa nova prijava (uloga se cita pri prijavi)
    private MockHttpSession staff(String role) throws Exception
    {
        String email = role.toLowerCase() + "-" + UUID.randomUUID() + "@test.rs";
        mvc.perform(json(post("/api/auth/register"), "{\"firstName\":\"Mira\",\"lastName\":\"Mirić\",\"email\":\"" + email + "\",\"password\":\"dugackaLozinka1\"}"))
                .andExpect(status().isCreated());
        jdbc.update("UPDATE UserAccount SET Role = ? WHERE Email = ?", role, email);
        return (MockHttpSession) mvc.perform(json(post("/api/auth/login"), "{\"email\":\"" + email + "\",\"password\":\"dugackaLozinka1\"}"))
                .andExpect(status().isOk())
                .andReturn().getRequest().getSession(false);
    }

    private record Placed(long id, MockHttpSession session) { }

    // gost kupi i izabere pouzece -> PROCESSING
    private Placed paidOrder(long productId, int quantity) throws Exception
    {
        MvcResult added = mvc.perform(json(post("/api/cart/items"), "{\"productId\":" + productId + ",\"quantity\":" + quantity + "}")).andReturn();
        Cookie cookie = added.getResponse().getCookie("CART_TOKEN");
        MvcResult created = mvc.perform(json(post("/api/orders"), "{\"recipientName\":\"Petar Petrović\",\"phone\":\"0641234567\",\"address\":\"Kneza Miloša 10\",\"email\":\"gost-" + UUID.randomUUID() + "@test.rs\"}").cookie(cookie))
                .andExpect(status().isCreated())
                .andReturn();
        Placed order = new Placed(((Number) JsonPath.read(created.getResponse().getContentAsString(), "$.id")).longValue(),
                (MockHttpSession) created.getRequest().getSession(false));
        mvc.perform(json(post("/api/orders/" + order.id() + "/payment"), "{\"method\":\"CASH_ON_DELIVERY\"}").session(order.session()))
                .andExpect(status().isOk());
        return order;
    }

    private MockHttpServletRequestBuilder moderatorPost(String path, MockHttpSession moderator)
    {
        return post(path).with(csrf()).session(moderator);
    }

    private void shipAndDeliver(long orderId, MockHttpSession moderator) throws Exception
    {
        mvc.perform(json(post("/api/moderator/orders/" + orderId + "/shipment"), "{\"courier\":\"D Express\",\"trackingNumber\":\"DE123456\"}").session(moderator))
                .andExpect(status().isOk());
        mvc.perform(moderatorPost("/api/moderator/orders/" + orderId + "/delivered", moderator))
                .andExpect(status().isOk());
    }

    private int stock(String column, long productId)
    {
        return jdbc.queryForObject("SELECT " + column + " FROM Stock WHERE ProductId = ?", Integer.class, productId);
    }

    // ---------- otprema i isporuka ----------

    // MVP glavni tok: pouzece -> moderator otpremi -> kupac vidi broj za pracenje -> kurir naplati -> isporuceno
    @Test
    void shipCollectCashAndDeliver() throws Exception
    {
        MockHttpSession moderator = staff("MODERATOR");
        Placed order = paidOrder(18, 2);                                  // Anker punjac, 30 na stanju, 5490
        assertThat(stock("Reserved", 18)).isEqualTo(2);

        mvc.perform(get("/api/moderator/orders").param("status", "PROCESSING").session(moderator))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[?(@.id == " + order.id() + ")].paymentMethod").value(hasItem("CASH_ON_DELIVERY")))
                .andExpect(jsonPath("$.items[?(@.id == " + order.id() + ")].paid").value(hasItem(false)));

        //otprema skida robu i sa kolicine i sa rezervacije
        mvc.perform(json(post("/api/moderator/orders/" + order.id() + "/shipment"), "{\"courier\":\" D Express \",\"trackingNumber\":\"DE123456\"}").session(moderator))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.order.status").value("SHIPPED"))
                .andExpect(jsonPath("$.order.shipment.courier").value("D Express"));
        assertThat(stock("Quantity", 18)).isEqualTo(28);
        assertThat(stock("Reserved", 18)).isZero();

        //kupac (gost u svojoj sesiji) vidi kurira i broj za pracenje
        mvc.perform(get("/api/orders/" + order.id()).session(order.session()))
                .andExpect(jsonPath("$.shipment.courier").value("D Express"))
                .andExpect(jsonPath("$.shipment.trackingNumber").value("DE123456"))
                .andExpect(jsonPath("$.shipment.deliveredAt").doesNotExist());

        // kurir naplatio pouzece
        mvc.perform(moderatorPost("/api/moderator/orders/" + order.id() + "/cash-payment", moderator))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paid").value(true))
                .andExpect(jsonPath("$.paymentMethod").value("CASH_ON_DELIVERY"));
        mvc.perform(moderatorPost("/api/moderator/orders/" + order.id() + "/cash-payment", moderator))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Uplata je već upisana!"));
        assertThat(jdbc.queryForObject("SELECT Amount FROM Payment WHERE CustomerOrderId = ? AND Method = 'CASH_ON_DELIVERY'", BigDecimal.class, order.id()))
                .isEqualByComparingTo("11470.00");

        mvc.perform(moderatorPost("/api/moderator/orders/" + order.id() + "/delivered", moderator))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.order.status").value("DELIVERED"))
                .andExpect(jsonPath("$.order.shipment.deliveredAt").exists())
                .andExpect(jsonPath("$.order.history[*].toStatus", contains("CREATED", "PROCESSING", "SHIPPED", "DELIVERED")));

        // u istoriji pise koji moderator je poslao paket
        assertThat(jdbc.queryForObject("SELECT u.Role FROM OrderStatusHistory h JOIN UserAccount u ON u.Id = h.ChangedById WHERE h.CustomerOrderId = ? AND h.ToStatus = 'SHIPPED'", String.class, order.id()))
                .isEqualTo("MODERATOR");
    }

    // nedozvoljeni prelazi vracaju 409 i ne menjaju nista
    @Test
    void onlyAllowedTransitions() throws Exception
    {
        MockHttpSession moderator = staff("MODERATOR");

        // neplacena porudzbina (CREATED) ne moze da se posalje (CREATED -> SHIPPED vraca 409)
        MvcResult added = mvc.perform(json(post("/api/cart/items"), "{\"productId\":17,\"quantity\":1}")).andReturn();
        MvcResult created = mvc.perform(json(post("/api/orders"), "{\"recipientName\":\"Ana Anić\",\"phone\":\"0641234567\",\"address\":\"Ulica 1\",\"email\":\"gost-" + UUID.randomUUID() + "@test.rs\"}")
                        .cookie(added.getResponse().getCookie("CART_TOKEN")))
                .andReturn();
        long unpaid = ((Number) JsonPath.read(created.getResponse().getContentAsString(), "$.id")).longValue();
        mvc.perform(json(post("/api/moderator/orders/" + unpaid + "/shipment"), "{\"courier\":\"D Express\",\"trackingNumber\":\"DE1\"}").session(moderator))
                .andExpect(status().isConflict());
        assertThat(stock("Quantity", 17)).isEqualTo(40);

        // placena, ali nije poslata: ne moze odmah "isporuceno", ni upis pouzeca
        Placed order = paidOrder(17, 1);
        mvc.perform(moderatorPost("/api/moderator/orders/" + order.id() + "/delivered", moderator))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Nedozvoljena promena statusa: PROCESSING -> DELIVERED!"));
        mvc.perform(moderatorPost("/api/moderator/orders/" + order.id() + "/cash-payment", moderator))
                .andExpect(status().isConflict());

        // dvaput poslata
        mvc.perform(json(post("/api/moderator/orders/" + order.id() + "/shipment"), "{\"courier\":\"D Express\",\"trackingNumber\":\"DE2\"}").session(moderator))
                .andExpect(status().isOk());
        mvc.perform(json(post("/api/moderator/orders/" + order.id() + "/shipment"), "{\"courier\":\"D Express\",\"trackingNumber\":\"DE3\"}").session(moderator))
                .andExpect(status().isConflict());
        assertThat(stock("Quantity", 17)).isEqualTo(39);                 // roba skinuta samo jednom

        // los unos
        mvc.perform(json(post("/api/moderator/orders/" + order.id() + "/shipment"), "{\"courier\":\"\",\"trackingNumber\":\"<script>\"}").session(moderator))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.courier").exists())
                .andExpect(jsonPath("$.fields.trackingNumber").exists());
        mvc.perform(moderatorPost("/api/moderator/orders/99999999/delivered", moderator))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/moderator/orders").param("status", "NESTO").session(moderator))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/api/moderator/orders/abc").session(moderator))
                .andExpect(status().isBadRequest());
    }

    // Uloge su razdvojene: admin vidi porudzbine, ali ih ne menja; kupac ne vidi nista
    @Test
    void adminCanReadButNotChange() throws Exception
    {
        MockHttpSession admin = staff("ADMIN");
        MockHttpSession customer = staff("CUSTOMER");
        Placed order = paidOrder(17, 1);

        mvc.perform(get("/api/moderator/orders").session(admin)).andExpect(status().isOk());
        mvc.perform(get("/api/moderator/orders/" + order.id()).session(admin)).andExpect(status().isOk());
        mvc.perform(get("/api/moderator/returns").session(admin)).andExpect(status().isOk());
        mvc.perform(json(post("/api/moderator/orders/" + order.id() + "/shipment"), "{\"courier\":\"D Express\",\"trackingNumber\":\"DE1\"}").session(admin))
                .andExpect(status().isForbidden());

        mvc.perform(get("/api/moderator/orders").session(customer)).andExpect(status().isForbidden());
        mvc.perform(get("/api/moderator/orders")).andExpect(status().isUnauthorized());
    }

    // ---------- povracaj i refundacija ----------

    // povracaj u roku -> odobren (nista se ne vraca dok roba ne stigne) -> roba primljena -> zaliha, novac, RETURNED
    @Test
    void approvedReturnRestocksAndRefunds() throws Exception
    {
        MockHttpSession moderator = staff("MODERATOR");
        Placed order = paidOrder(16, 2);                                  // Logitech MX Master 3S, 14 na stanju, 13990
        mvc.perform(json(post("/api/moderator/orders/" + order.id() + "/shipment"), "{\"courier\":\"Post Express\",\"trackingNumber\":\"PE-55\"}").session(moderator));
        mvc.perform(moderatorPost("/api/moderator/orders/" + order.id() + "/cash-payment", moderator));
        mvc.perform(moderatorPost("/api/moderator/orders/" + order.id() + "/delivered", moderator));
        assertThat(stock("Quantity", 16)).isEqualTo(12);

        // kupac trazi povracaj 
        mvc.perform(json(post("/api/orders/" + order.id() + "/return"), "{\"reason\":\"Ne radi levi klik.\"}").session(order.session()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.returnRequest.status").value("REQUESTED"))
                .andExpect(jsonPath("$.returnRequest.reason").value("Ne radi levi klik."));
        mvc.perform(json(post("/api/orders/" + order.id() + "/return"), "{\"reason\":\"Opet trazim.\"}").session(order.session()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Zahtev za povraćaj za ovu porudžbinu već postoji!"));

        MvcResult list = mvc.perform(get("/api/moderator/returns").param("status", "REQUESTED").session(moderator))
                .andExpect(status().isOk())
                .andReturn();
        Number returnId = JsonPath.<java.util.List<Number>>read(list.getResponse().getContentAsString(), "$.items[?(@.orderId == " + order.id() + ")].id").getFirst();

        // roba jos nije odobrena -> ne moze da se primi
        mvc.perform(moderatorPost("/api/moderator/returns/" + returnId + "/received", moderator))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Roba može da se primi samo za odobren povraćaj!"));

        // odobreno: kupac salje robu, zaliha i novac jos ne
        mvc.perform(moderatorPost("/api/moderator/returns/" + returnId + "/approve", moderator))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("APPROVED"))
                .andExpect(jsonPath("$.processedAt").exists())
                .andExpect(jsonPath("$.receivedAt").doesNotExist())
                .andExpect(jsonPath("$.refunded").value(0));
        assertThat(stock("Quantity", 16)).isEqualTo(12);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM Refund r JOIN Payment p ON p.Id = r.PaymentId WHERE p.CustomerOrderId = ?", Integer.class, order.id()))
                .isZero();
        mvc.perform(get("/api/orders/" + order.id()).session(order.session()))
                .andExpect(jsonPath("$.status").value("DELIVERED"))
                .andExpect(jsonPath("$.returnRequest.status").value("APPROVED"));
        mvc.perform(get("/api/moderator/returns").param("status", "APPROVED").session(moderator))
                .andExpect(jsonPath("$.items[*].id", hasItem(returnId.intValue())));

        // drugi put odobren: vec odluceno
        mvc.perform(moderatorPost("/api/moderator/returns/" + returnId + "/approve", moderator))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("O ovom zahtevu je već odlučeno!"));

        // roba stigla
        mvc.perform(moderatorPost("/api/moderator/returns/" + returnId + "/received", moderator))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("RECEIVED"))
                .andExpect(jsonPath("$.receivedAt").exists())
                .andExpect(jsonPath("$.refunded").value(28470.0));         // 2 x 13990 + 490
        assertThat(stock("Quantity", 16)).isEqualTo(14);
        mvc.perform(get("/api/orders/" + order.id()).session(order.session()))
                .andExpect(jsonPath("$.status").value("RETURNED"))
                .andExpect(jsonPath("$.returnRequest.status").value("RECEIVED"))
                .andExpect(jsonPath("$.returnRequest.receivedAt").exists());

        // drugi put primljena, ili odbijena posle prijema: nista se ne vraca dvaput
        mvc.perform(moderatorPost("/api/moderator/returns/" + returnId + "/received", moderator))
                .andExpect(status().isConflict());
        mvc.perform(moderatorPost("/api/moderator/returns/" + returnId + "/reject", moderator))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("O ovom zahtevu je već odlučeno!"));
        assertThat(stock("Quantity", 16)).isEqualTo(14);
        assertThat(jdbc.queryForObject("SELECT SUM(r.Amount) FROM Refund r JOIN Payment p ON p.Id = r.PaymentId WHERE p.CustomerOrderId = ?", BigDecimal.class, order.id()))
                .isEqualByComparingTo("28470.00");
    }

    // placeno karticom, vec je delimicno vraceno 1000 -> refundira se samo ostatak, zbir = uplaceno
    @Test
    void refundNeverExceedsPaidAmount() throws Exception
    {
        MockHttpSession moderator = staff("MODERATOR");
        Placed order = paidOrder(17, 2);                                  // Logitech K120, 1490
        // kao da je placeno karticom (uspesno placanje upisano) i da je ranije vraceno 1000
        jdbc.update("INSERT INTO Payment (CustomerOrderId, Method, Amount, Successful, TransactionId) VALUES (?, 'CARD', 3470.00, TRUE, ?)", order.id(), "tx_" + UUID.randomUUID());
        Long paymentId = jdbc.queryForObject("SELECT Id FROM Payment WHERE CustomerOrderId = ?", Long.class, order.id());
        jdbc.update("INSERT INTO Refund (PaymentId, Amount) VALUES (?, 1000.00)", paymentId);

        mvc.perform(get("/api/moderator/orders/" + order.id()).session(moderator))
                .andExpect(jsonPath("$.paymentMethod").value("CARD"))
                .andExpect(jsonPath("$.paid").value(true))
                .andExpect(jsonPath("$.refunded").value(1000.0));

        shipAndDeliver(order.id(), moderator);
        // placeno karticom: kurir nema sta da naplati
        mvc.perform(moderatorPost("/api/moderator/orders/" + order.id() + "/cash-payment", moderator))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Porudžbina je plaćena karticom!"));

        mvc.perform(json(post("/api/orders/" + order.id() + "/return"), "{\"reason\":\"Pogresan raspored tastera.\"}").session(order.session()))
                .andExpect(status().isCreated());
        Long returnId = jdbc.queryForObject("SELECT Id FROM ReturnRequest WHERE CustomerOrderId = ?", Long.class, order.id());

        mvc.perform(moderatorPost("/api/moderator/returns/" + returnId + "/approve", moderator))
                .andExpect(status().isOk());
        mvc.perform(moderatorPost("/api/moderator/returns/" + returnId + "/received", moderator))
                .andExpect(jsonPath("$.refunded").value(3470.0));
        assertThat(jdbc.queryForObject("SELECT SUM(Amount) FROM Refund WHERE PaymentId = ?", BigDecimal.class, paymentId))
                .isEqualByComparingTo("3470.00");
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM Refund WHERE PaymentId = ? AND Amount = 2470.00", Integer.class, paymentId)).isEqualTo(1);
    }

    // odbijen povracaj -> porudzbina ostaje DELIVERED, roba i novac ostaju
    @Test
    void rejectedReturnChangesNothing() throws Exception
    {
        MockHttpSession moderator = staff("MODERATOR");
        Placed order = paidOrder(17, 1);
        shipAndDeliver(order.id(), moderator);
        mvc.perform(json(post("/api/orders/" + order.id() + "/return"), "{\"reason\":\"Predomislio sam se.\"}").session(order.session()));
        Long returnId = jdbc.queryForObject("SELECT Id FROM ReturnRequest WHERE CustomerOrderId = ?", Long.class, order.id());

        mvc.perform(moderatorPost("/api/moderator/returns/" + returnId + "/reject", moderator))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("REJECTED"))
                .andExpect(jsonPath("$.refunded").value(0));
        mvc.perform(get("/api/orders/" + order.id()).session(order.session()))
                .andExpect(jsonPath("$.status").value("DELIVERED"))
                .andExpect(jsonPath("$.returnRequest.status").value("REJECTED"));
        assertThat(stock("Quantity", 17)).isEqualTo(39);
    }

    // odobren, ali paket nije stigao -> moderator ga odbije; roba i novac ostaju, primanje vise nije moguce
    @Test
    void approvedReturnCanStillBeRejected() throws Exception
    {
        MockHttpSession moderator = staff("MODERATOR");
        MockHttpSession admin = staff("ADMIN");
        Placed order = paidOrder(17, 1);
        shipAndDeliver(order.id(), moderator);
        mvc.perform(json(post("/api/orders/" + order.id() + "/return"), "{\"reason\":\"Stigla je pogresna boja.\"}").session(order.session()));
        Long returnId = jdbc.queryForObject("SELECT Id FROM ReturnRequest WHERE CustomerOrderId = ?", Long.class, order.id());
        mvc.perform(moderatorPost("/api/moderator/returns/" + returnId + "/approve", moderator))
                .andExpect(status().isOk());

        // admin vidi, ali ne prima robu
        mvc.perform(moderatorPost("/api/moderator/returns/" + returnId + "/received", admin))
                .andExpect(status().isForbidden());

        mvc.perform(moderatorPost("/api/moderator/returns/" + returnId + "/reject", moderator))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("REJECTED"))
                .andExpect(jsonPath("$.refunded").value(0));
        mvc.perform(moderatorPost("/api/moderator/returns/" + returnId + "/received", moderator))
                .andExpect(status().isConflict());
        mvc.perform(get("/api/orders/" + order.id()).session(order.session()))
                .andExpect(jsonPath("$.status").value("DELIVERED"))
                .andExpect(jsonPath("$.returnRequest.status").value("REJECTED"));
        assertThat(stock("Quantity", 17)).isEqualTo(39);
    }

    // samo isporucena, samo u roku od 14 dana, samo svoja porudzbina
    @Test
    void returnRules() throws Exception
    {
        MockHttpSession moderator = staff("MODERATOR");

        // jos nije isporucena
        Placed processing = paidOrder(17, 1);
        mvc.perform(json(post("/api/orders/" + processing.id() + "/return"), "{\"reason\":\"Ne treba mi vise.\"}").session(processing.session()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Povraćaj može da se zatraži samo za isporučenu porudžbinu!"));

        // isporucena pre 15 dana
        Placed old = paidOrder(17, 1);
        shipAndDeliver(old.id(), moderator);
        jdbc.update("UPDATE Shipment SET ShippedAt = NOW() - INTERVAL 16 DAY, DeliveredAt = NOW() - INTERVAL 15 DAY WHERE CustomerOrderId = ?", old.id());
        mvc.perform(json(post("/api/orders/" + old.id() + "/return"), "{\"reason\":\"Ne treba mi vise.\"}").session(old.session()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Rok za povraćaj (14 dana od isporuke) je istekao!"));

        // tudja porudzbina (IDOR) i prekratak razlog
        Placed fresh = paidOrder(17, 1);
        shipAndDeliver(fresh.id(), moderator);
        mvc.perform(json(post("/api/orders/" + fresh.id() + "/return"), "{\"reason\":\"Ne treba mi vise.\"}").session(old.session()))
                .andExpect(status().isNotFound());
        mvc.perform(json(post("/api/orders/" + fresh.id() + "/return"), "{\"reason\":\"Ne treba mi vise.\"}"))
                .andExpect(status().isNotFound());
        mvc.perform(json(post("/api/orders/" + fresh.id() + "/return"), "{\"reason\":\"x\"}").session(fresh.session()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.reason").exists());

        // nepostojeci zahtev
        mvc.perform(moderatorPost("/api/moderator/returns/99999999/approve", moderator))
                .andExpect(status().isNotFound());
        mvc.perform(moderatorPost("/api/moderator/returns/99999999/received", moderator))
                .andExpect(status().isNotFound());
    }
}
