package fin.onlineshop.auth;

import com.jayway.jsonpath.JsonPath;
import fin.onlineshop.TestcontainersConfiguration;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@Transactional
class AccountDeletionTest {

    private static final String PASSWORD = "dugackaLozinka1";
    private static final String CONFIRM = "{\"password\":\"" + PASSWORD + "\"}";

    @Autowired
    MockMvc mvc;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    EntityManager entityManager;

    private final String email = "brisanje-" + UUID.randomUUID() + "@test.rs";
    private long id;

    private ResultActions send(String method, String path, String json, MockHttpSession session) throws Exception
    {
        var builder = request(HttpMethod.valueOf(method), path).with(csrf()).contentType(MediaType.APPLICATION_JSON).content(json);
        return mvc.perform(session == null ? builder : builder.session(session));
    }

    private ResultActions register() throws Exception
    {
        return send("POST", "/api/auth/register", "{\"firstName\":\"Milica\",\"lastName\":\"Milić\",\"email\":\"" + email + "\",\"password\":\"" + PASSWORD + "\"}", null)
                .andExpect(status().isCreated());
    }

    private MockHttpSession customer() throws Exception
    {
        register();
        entityManager.flush();
        id = jdbc.queryForObject("SELECT Id FROM UserAccount WHERE Email = ?", Long.class, email);
        return login();
    }

    private MockHttpSession login() throws Exception
    {
        return (MockHttpSession) send("POST", "/api/auth/login", "{\"email\":\"" + email + "\",\"password\":\"" + PASSWORD + "\"}", null)
                .andExpect(status().isOk()).andReturn().getRequest().getSession(false);
    }

    private long order(Long userId, String orderStatus, String suffix)
    {
        String number = "PO-2026-222222" + suffix;
        jdbc.update("""
                INSERT INTO CustomerOrder (Number, UserAccountId, CustomerEmail, RecipientName, Phone, Status, ShippingAddress, Subtotal, ShippingFee, Total, ReservationExpiresAt)
                VALUES (?, ?, ?, 'Milica Milić', '0641234567', ?, 'Kneza Miloša 10', 100, 490, 590, NOW())
                """, number, userId, email, orderStatus);
        return jdbc.queryForObject("SELECT Id FROM CustomerOrder WHERE Number = ?", Long.class, number);
    }

    private Map<String, Object> row(String sql, Object... args)
    {
        entityManager.flush();
        return jdbc.queryForMap(sql, args);
    }

    private int count(String sql, Object... args)
    {
        entityManager.flush();
        return jdbc.queryForObject(sql, Integer.class, args);
    }

    @Test
    void deletionRemovesPersonalDataButKeepsOrders() throws Exception
    {
        MockHttpSession session = customer();
        long delivered = order(id, "DELIVERED", "22");
        long guest = order(null, "DELIVERED", "23");
        jdbc.update("INSERT INTO ReturnRequest (CustomerOrderId, Reason, Status, ProcessedAt) VALUES (?, 'Zovite me na 0641234567', 'REJECTED', NOW())", delivered);
        long cancelled = order(id, "CANCELLED", "24");
        jdbc.update("INSERT INTO OrderStatusHistory (CustomerOrderId, FromStatus, ToStatus, Comment) VALUES (?, 'PROCESSING', 'CANCELLED', 'Otkazala prodavnica: Milica se ne javlja')", cancelled);
        send("POST", "/api/cart/items", "{\"productId\":1,\"quantity\":1}", session).andExpect(status().isOk());
        send("POST", "/api/auth/password-reset/request", "{\"email\":\"" + email + "\"}", null).andExpect(status().isNoContent());

        send("DELETE", "/api/account", CONFIRM, session).andExpect(status().isNoContent()).andExpect(cookie().maxAge("KNOWN_DEVICE_" + id, 0));

        Map<String, Object> account = row("SELECT * FROM UserAccount WHERE Id = ?", id);
        assertThat(account).containsEntry("FirstName", "Obrisan").containsEntry("LastName", "korisnik").containsEntry("Active", false);
        assertThat(account.get("DeletedAt")).isNotNull();
        assertThat((String) account.get("Email")).endsWith("@deleted.invalid");

        Map<String, Object> order = row("SELECT * FROM CustomerOrder WHERE Id = ?", delivered);
        assertThat(order).containsEntry("RecipientName", "Obrisan korisnik").containsEntry("Phone", "000000").containsEntry("ShippingAddress", "Obrisano")
                .containsEntry("CustomerEmail", account.get("Email")).containsEntry("UserAccountId", id);
        assertThat(order.get("Total").toString()).isEqualTo("590.00");
        assertThat(row("SELECT Reason FROM ReturnRequest WHERE CustomerOrderId = ?", delivered)).containsEntry("Reason", "Obrisano");
        assertThat(row("SELECT Comment FROM OrderStatusHistory WHERE CustomerOrderId = ?", cancelled)).containsEntry("Comment", "Otkazala prodavnica");
        assertThat(row("SELECT * FROM CustomerOrder WHERE Id = ?", guest)).containsEntry("RecipientName", "Milica Milić");

        assertThat(count("SELECT COUNT(*) FROM Cart WHERE UserAccountId = ?", id)).isZero();
        assertThat(count("SELECT COUNT(*) FROM PasswordResetToken WHERE UserAccountId = ?", id)).isZero();
        assertThat(count("SELECT COUNT(*) FROM AuditLog WHERE Action = 'ACCOUNT_DELETED' AND UserAccountId = ?", id)).isEqualTo(1);
    }

    @Test
    void deletionLogsOutEverywhereAndFreesEmail() throws Exception
    {
        MockHttpSession other = customer();
        MockHttpSession session = login();
        send("DELETE", "/api/account", CONFIRM, session).andExpect(status().isNoContent());

        assertThat(session.isInvalid()).isTrue();
        send("GET", "/api/orders", "", other).andExpect(status().isUnauthorized());
        send("POST", "/api/auth/login", "{\"email\":\"" + email + "\",\"password\":\"" + PASSWORD + "\"}", null).andExpect(status().isUnauthorized());
        String again = register().andReturn().getResponse().getContentAsString();
        assertThat(((Number) JsonPath.read(again, "$.id")).longValue()).isNotEqualTo(id);
    }

    @Test
    void wrongPasswordDeletesNothingAndIsSlowedDown() throws Exception
    {
        MockHttpSession session = customer();
        send("DELETE", "/api/account", "{}", session).andExpect(status().isBadRequest());
        for (int i = 0; i < 5; i++)
        {
            send("DELETE", "/api/account", "{\"password\":\"pogresna\"}", session).andExpect(status().isBadRequest()).andExpect(jsonPath("$.fields.password").exists());
        }
        send("DELETE", "/api/account", CONFIRM, session).andExpect(status().isTooManyRequests());
        assertThat(count("SELECT COUNT(*) FROM UserAccount WHERE Email = ? AND DeletedAt IS NULL", email)).isEqualTo(1);
    }

    @ParameterizedTest
    @ValueSource(strings = {"CREATED", "PROCESSING", "SHIPPED"})
    void openOrderBlocksDeletion(String orderStatus) throws Exception
    {
        MockHttpSession session = customer();
        order(id, orderStatus, "22");
        send("DELETE", "/api/account", CONFIRM, session).andExpect(status().isConflict());
        assertThat(count("SELECT COUNT(*) FROM CustomerOrder WHERE UserAccountId = ? AND CustomerEmail = ?", id, email)).isEqualTo(1);
    }

    @Test
    void openReturnBlocksDeletion() throws Exception
    {
        MockHttpSession session = customer();
        jdbc.update("INSERT INTO ReturnRequest (CustomerOrderId, Reason) VALUES (?, 'Ne odgovara')", order(id, "DELIVERED", "22"));
        send("DELETE", "/api/account", CONFIRM, session).andExpect(status().isConflict());
    }

    @ParameterizedTest
    @ValueSource(strings = {"MODERATOR", "ADMIN"})
    void staffCannotDeleteThemselves(String role) throws Exception
    {
        customer();
        jdbc.update("UPDATE UserAccount SET Role = ? WHERE Id = ?", role, id);
        entityManager.clear();
        send("DELETE", "/api/account", CONFIRM, login()).andExpect(status().isForbidden());
    }
}
