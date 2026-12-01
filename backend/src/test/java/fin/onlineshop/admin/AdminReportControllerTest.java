package fin.onlineshop.admin;

import fin.onlineshop.TestcontainersConfiguration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// IZV-01..03 nad podacima iz 2019. (ostali testovi prave porudzbine sa danasnjim datumom, pa se ne mesaju).
// @Transactional: posle svakog testa sve se vraca.
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@Transactional
class AdminReportControllerTest {

    private static final RequestPostProcessor ADMIN = user("admin@test.rs").roles("ADMIN");

    @Autowired
    MockMvc mvc;

    @Autowired
    JdbcTemplate jdbc;

    private long productA;
    private long productB;
    private long ana;
    private long marko;
    private int nextNumber = 1;

    private long insertUser(String firstName)
    {
        String email = firstName.toLowerCase() + "-" + UUID.randomUUID() + "@test.rs";
        jdbc.update("INSERT INTO UserAccount (Email, PasswordHash, FirstName, LastName, Role) VALUES (?, 'x', ?, 'Test', 'CUSTOMER')", email, firstName);
        return jdbc.queryForObject("SELECT Id FROM UserAccount WHERE Email = ?", Long.class, email);
    }

    // porudzbina sa jednom stavkom; Total = cena * kolicina + 490
    private long insertOrder(Long userId, String status, String createdAt, long productId, int quantity, String price)
    {
        BigDecimal subtotal = new BigDecimal(price).multiply(BigDecimal.valueOf(quantity));
        String number = String.format("PO-2019-%04d", 9000 + nextNumber++);
        jdbc.update("""
                INSERT INTO CustomerOrder (Number, UserAccountId, CustomerEmail, RecipientName, Phone, Status, ShippingAddress,
                                           Subtotal, ShippingFee, Total, ReservationExpiresAt, CreatedAt)
                VALUES (?, ?, 'kupac@test.rs', 'Test Kupac', '0601234567', ?, 'Ulica 1, Beograd', ?, 490.00, ?, ?, ?)
                """, number, userId, status, subtotal, subtotal.add(new BigDecimal("490.00")), createdAt, createdAt);
        long orderId = jdbc.queryForObject("SELECT Id FROM CustomerOrder WHERE Number = ?", Long.class, number);
        jdbc.update("INSERT INTO OrderItem (CustomerOrderId, ProductId, Name, Price, VatRate, Quantity) VALUES (?, ?, 'stari naziv', ?, 20.00, ?)",
                orderId, productId, price, quantity);
        return orderId;
    }

    private long insertPayment(long orderId, String amount, boolean successful, String createdAt)
    {
        jdbc.update("INSERT INTO Payment (CustomerOrderId, Method, Amount, Successful, TransactionId, CreatedAt) VALUES (?, 'CARD', ?, ?, ?, ?)",
                orderId, amount, successful, UUID.randomUUID().toString(), createdAt);
        return jdbc.queryForObject("SELECT MAX(Id) FROM Payment WHERE CustomerOrderId = ?", Long.class, orderId);
    }

    @BeforeEach
    void data()
    {
        List<Long> products = jdbc.queryForList("SELECT Id FROM Product ORDER BY Id LIMIT 2", Long.class);
        productA = products.get(0);
        productB = products.get(1);
        ana = insertUser("Ana");
        marko = insertUser("Marko");

        // mart 2019: Ana 2 x A po 1000 (placeno), Marko 5 x B po 100 (placeno, pa vraceno 200 u aprilu)
        long o1 = insertOrder(ana, "DELIVERED", "2019-03-10 10:00:00", productA, 2, "1000.00");
        insertPayment(o1, "2490.00", false, "2019-03-10 10:01:00");   // prvi pokusaj odbijen: ne racuna se
        insertPayment(o1, "2490.00", true, "2019-03-10 10:02:00");
        long o2 = insertOrder(marko, "SHIPPED", "2019-03-20 10:00:00", productB, 5, "100.00");
        long p2 = insertPayment(o2, "990.00", true, "2019-03-20 10:01:00");
        jdbc.update("INSERT INTO Refund (PaymentId, Amount, CreatedAt) VALUES (?, 200.00, '2019-04-02 09:00:00')", p2);

        // april 2019: gost (nema nalog) 1 x A, pouzece jos nije naplaceno (PROCESSING) -> racuna se u proizvode, ne u kupce
        insertOrder(null, "PROCESSING", "2019-04-05 10:00:00", productA, 1, "1000.00");

        // ne racunaju se: neplacena, otkazana, vracena
        insertOrder(ana, "CREATED", "2019-04-06 10:00:00", productB, 50, "100.00");
        insertOrder(marko, "CANCELLED", "2019-04-07 10:00:00", productB, 50, "100.00");
        insertOrder(marko, "RETURNED", "2019-04-08 10:00:00", productB, 50, "100.00");

        // van perioda
        long late = insertOrder(marko, "DELIVERED", "2019-06-01 00:00:00", productB, 9, "100.00");
        insertPayment(late, "1390.00", true, "2019-06-01 00:00:00");
    }

    @Test
    void salesByMonthWithEmptyMonths() throws Exception
    {
        mvc.perform(get("/api/admin/reports/sales").param("from", "2019-03-01").param("to", "2019-05-31").with(ADMIN))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(3)))
                .andExpect(jsonPath("$[0].month").value("2019-03"))
                .andExpect(jsonPath("$[0].paid").value(3480.00))
                .andExpect(jsonPath("$[0].refunded").value(0.0))
                .andExpect(jsonPath("$[0].net").value(3480.00))
                .andExpect(jsonPath("$[0].orders").value(2))
                .andExpect(jsonPath("$[1].month").value("2019-04"))
                .andExpect(jsonPath("$[1].paid").value(0.0))
                .andExpect(jsonPath("$[1].refunded").value(200.00))
                .andExpect(jsonPath("$[1].net").value(-200.00))
                .andExpect(jsonPath("$[2].month").value("2019-05"))
                .andExpect(jsonPath("$[2].orders").value(0));

        // "to" je ukljucen ceo dan: 1. jun 00:00 ulazi
        mvc.perform(get("/api/admin/reports/sales").param("from", "2019-06-01").param("to", "2019-06-01").with(ADMIN))
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].paid").value(1390.00));
    }

    @Test
    void topProductsCountOnlyRealOrders() throws Exception
    {
        mvc.perform(get("/api/admin/reports/products").param("from", "2019-03-01").param("to", "2019-05-31").with(ADMIN))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].productId").value(productB))
                .andExpect(jsonPath("$[0].quantity").value(5))
                .andExpect(jsonPath("$[0].revenue").value(500.00))
                .andExpect(jsonPath("$[1].productId").value(productA))
                .andExpect(jsonPath("$[1].quantity").value(3))       // Ana 2 + gost 1
                .andExpect(jsonPath("$[1].revenue").value(3000.00))
                .andExpect(jsonPath("$[1].name").value(jdbc.queryForObject("SELECT Name FROM Product WHERE Id = ?", String.class, productA)));

        mvc.perform(get("/api/admin/reports/products").param("from", "2019-03-01").param("to", "2019-05-31").param("limit", "1").with(ADMIN))
                .andExpect(jsonPath("$", hasSize(1)));
    }

    @Test
    void topCustomersOnlyWithAccount() throws Exception
    {
        mvc.perform(get("/api/admin/reports/customers").param("from", "2019-03-01").param("to", "2019-05-31").with(ADMIN))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].userId").value(ana))
                .andExpect(jsonPath("$[0].firstName").value("Ana"))
                .andExpect(jsonPath("$[0].orders").value(1))
                .andExpect(jsonPath("$[0].spent").value(2490.00))
                .andExpect(jsonPath("$[1].userId").value(marko))
                .andExpect(jsonPath("$[1].spent").value(990.00));
    }

    @Test
    void defaultsAndBadParameters() throws Exception
    {
        // bez datuma: poslednjih 12 meseci
        mvc.perform(get("/api/admin/reports/sales").with(ADMIN))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(12)));
        mvc.perform(get("/api/admin/reports/products").with(ADMIN)).andExpect(status().isOk());
        mvc.perform(get("/api/admin/reports/customers").with(ADMIN)).andExpect(status().isOk());

        mvc.perform(get("/api/admin/reports/sales").param("from", "2019-05-01").param("to", "2019-03-01").with(ADMIN))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.from").exists());
        mvc.perform(get("/api/admin/reports/sales").param("from", "0001-01-01").param("to", "2019-03-01").with(ADMIN))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/api/admin/reports/sales").param("from", "1.3.2019").with(ADMIN))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/api/admin/reports/products").param("limit", "0").with(ADMIN))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.limit").exists());
        mvc.perform(get("/api/admin/reports/customers").param("limit", "51").with(ADMIN))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/api/admin/reports/customers").param("limit", "abc").with(ADMIN))
                .andExpect(status().isBadRequest());

        // samo admin
        mvc.perform(get("/api/admin/reports/sales").with(user("m@test.rs").roles("MODERATOR"))).andExpect(status().isForbidden());
        mvc.perform(get("/api/admin/reports/sales")).andExpect(status().isUnauthorized());
    }
}
