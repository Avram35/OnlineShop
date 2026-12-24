package fin.onlineshop.audit;

import com.jayway.jsonpath.JsonPath;
import fin.onlineshop.TestcontainersConfiguration;
import fin.onlineshop.audit.service.AuditCleanupJob;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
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

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@Transactional
class AuditLogTest {

    private static final String PASSWORD = "dugackaLozinka1";

    @Autowired
    MockMvc mvc;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    EntityManager entityManager;

    @Autowired
    AuditCleanupJob cleanupJob;

    private final String email = "audit-" + UUID.randomUUID() + "@test.rs";

    private ResultActions send(String method, String path, String json, MockHttpSession session) throws Exception
    {
        var builder = request(HttpMethod.valueOf(method), path).with(csrf()).with(r -> { r.setRemoteAddr("203.0.113.7"); return r; })
                .contentType(MediaType.APPLICATION_JSON).content(json);
        return mvc.perform(session == null ? builder : builder.session(session));
    }

    private long register(String address) throws Exception
    {
        String body = send("POST", "/api/auth/register", "{\"firstName\":\"Ana\",\"lastName\":\"Test\",\"email\":\"" + address + "\",\"password\":\"" + PASSWORD + "\"}", null)
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(body, "$.id")).longValue();
    }

    private ResultActions login(String address, String password) throws Exception
    {
        return send("POST", "/api/auth/login", "{\"email\":\"" + address + "\",\"password\":\"" + password + "\"}", null);
    }

    private long adminId;

    private MockHttpSession admin() throws Exception
    {
        String address = "admin-" + email;
        adminId = register(address);
        jdbc.update("UPDATE UserAccount SET Role = 'ADMIN' WHERE Id = ?", adminId);
        entityManager.clear();
        return (MockHttpSession) login(address, PASSWORD).andExpect(status().isOk()).andReturn().getRequest().getSession(false);
    }

    private Map<String, Object> last(String action)
    {
        entityManager.flush();
        return jdbc.queryForList("SELECT * FROM AuditLog WHERE Action = ? ORDER BY Id DESC LIMIT 1", action).getFirst();
    }

    private int count()
    {
        entityManager.flush();
        return jdbc.queryForObject("SELECT COUNT(*) FROM AuditLog", Integer.class);
    }

    @Test
    void loginsAreRecordedWithoutPasswordOrTypedEmail() throws Exception
    {
        long id = register(email);
        assertThat(last("ACCOUNT_REGISTERED")).containsEntry("Entity", "UserAccount#" + id).containsEntry("UserAccountId", id);

        login(email, PASSWORD).andExpect(status().isOk());
        assertThat(last("LOGIN_SUCCESS")).containsEntry("UserAccountId", id).containsEntry("IpAddress", "203.0.113.7");

        login(email, "pogresnaLozinka1").andExpect(status().isUnauthorized());
        assertThat(last("LOGIN_FAILED")).containsEntry("Entity", "UserAccount#" + id).containsEntry("UserAccountId", null);

        login("nema-" + email, "pogresnaLozinka1").andExpect(status().isUnauthorized());
        assertThat(last("LOGIN_FAILED")).containsEntry("Entity", null).containsEntry("NewValue", null);

        List<Map<String, Object>> all = jdbc.queryForList("SELECT * FROM AuditLog");
        assertThat(all.toString()).doesNotContain("pogresnaLozinka1").doesNotContain(PASSWORD).doesNotContain(email);
    }

    @Test
    void passwordEventsAreRecorded() throws Exception
    {
        long id = register(email);
        MockHttpSession session = (MockHttpSession) login(email, PASSWORD).andReturn().getRequest().getSession(false);

        send("POST", "/api/auth/password-reset/request", "{\"email\":\"" + email + "\"}", null).andExpect(status().isNoContent());
        assertThat(last("PASSWORD_RESET_REQUESTED")).containsEntry("Entity", "UserAccount#" + id);

        send("PUT", "/api/account/password", "{\"currentPassword\":\"" + PASSWORD + "\",\"newPassword\":\"novaLozinka12345\"}", session).andExpect(status().isNoContent());
        assertThat(last("PASSWORD_CHANGED")).containsEntry("UserAccountId", id).containsEntry("NewValue", null);
    }

    @Test
    void adminChangesAreRecordedWithOldAndNewValue() throws Exception
    {
        MockHttpSession admin = admin();
        long user = register(email);

        send("PUT", "/api/admin/users/" + user + "/role", "{\"role\":\"MODERATOR\"}", admin).andExpect(status().isOk());
        assertThat(last("ROLE_CHANGED")).containsEntry("UserAccountId", adminId).containsEntry("Entity", "UserAccount#" + user)
                .containsEntry("OldValue", "{\"role\":\"CUSTOMER\"}").containsEntry("NewValue", "{\"role\":\"MODERATOR\"}");

        send("PUT", "/api/admin/users/" + user + "/active", "{\"active\":false}", admin).andExpect(status().isOk());
        assertThat(last("ACCOUNT_ACTIVE_CHANGED")).containsEntry("OldValue", "{\"active\":true}").containsEntry("NewValue", "{\"active\":false}");

        String created = send("POST", "/api/admin/products", "{\"categoryId\":2,\"name\":\"Audit proizvod\",\"price\":100}", admin)
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        long product = ((Number) JsonPath.read(created, "$.id")).longValue();
        assertThat(last("PRODUCT_CREATED")).containsEntry("Entity", "Product#" + product).containsEntry("OldValue", null);

        send("PUT", "/api/admin/products/" + product, "{\"categoryId\":2,\"name\":\"Audit proizvod\",\"price\":80.50}", admin).andExpect(status().isOk());
        Map<String, Object> updated = last("PRODUCT_UPDATED");
        assertThat((String) updated.get("OldValue")).startsWith("{\"price\":100").doesNotContain("name");
        assertThat((String) updated.get("NewValue")).startsWith("{\"price\":80.5").doesNotContain("name");

        send("PUT", "/api/admin/stock/" + product, "{\"quantity\":7}", admin).andExpect(status().isOk());
        assertThat(last("STOCK_CHANGED")).containsEntry("OldValue", "{\"quantity\":0}").containsEntry("NewValue", "{\"quantity\":7}");
    }

    @Test
    void rejectedAndEmptyChangesAreNotRecorded() throws Exception
    {
        MockHttpSession admin = admin();
        long user = register(email);
        int before = count();

        send("PUT", "/api/admin/users/" + user + "/role", "{\"role\":\"CUSTOMER\"}", admin).andExpect(status().isOk());
        send("PUT", "/api/admin/users/99999999/role", "{\"role\":\"ADMIN\"}", admin).andExpect(status().isNotFound());
        assertThat(count()).isEqualTo(before);
    }

    @Test
    void adminReadsAndFiltersLogOthersCannot() throws Exception
    {
        MockHttpSession admin = admin();
        long user = register(email);
        MockHttpSession customer = (MockHttpSession) login(email, PASSWORD).andReturn().getRequest().getSession(false);
        send("PUT", "/api/admin/users/" + user + "/role", "{\"role\":\"MODERATOR\"}", admin).andExpect(status().isOk());

        mvc.perform(get("/api/admin/audit-log").param("userId", String.valueOf(user)).session(admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalItems").value(3))
                .andExpect(jsonPath("$.items[0].action").value("ROLE_CHANGED"))
                .andExpect(jsonPath("$.items[0].userId").value((int) adminId))
                .andExpect(jsonPath("$.items[0].userEmail").value("admin-" + email))
                .andExpect(jsonPath("$.items[0].entity").value("UserAccount#" + user))
                .andExpect(jsonPath("$.items[0].ipAddress").value("203.0.113.7"));
        mvc.perform(get("/api/admin/audit-log").param("userId", String.valueOf(user)).param("action", "LOGIN_SUCCESS").session(admin))
                .andExpect(jsonPath("$.totalItems").value(1));
        mvc.perform(get("/api/admin/audit-log").param("action", "NESTO").session(admin)).andExpect(status().isBadRequest());

        mvc.perform(get("/api/admin/audit-log")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/admin/audit-log").session(customer)).andExpect(status().is4xxClientError());
    }

    @Test
    void onlyRecordsOlderThanOneYearAreDeleted() throws Exception
    {
        register(email);
        entityManager.flush();
        jdbc.update("INSERT INTO AuditLog (Action, CreatedAt) VALUES ('LOGIN_FAILED', NOW() - INTERVAL 13 MONTH), ('LOGIN_FAILED', NOW() - INTERVAL 11 MONTH)");
        int before = count();

        cleanupJob.deleteOldRecords();
        assertThat(count()).isEqualTo(before - 1);
        assertThatThrownBy(() -> jdbc.update("DELETE FROM AuditLog WHERE CreatedAt < NOW() - INTERVAL 10 MONTH")).hasMessageContaining("append-only");
    }

    @Test
    void databaseRejectsChangingAndDeletingRecords() throws Exception
    {
        register(email);
        entityManager.flush();
        assertThatThrownBy(() -> jdbc.update("UPDATE AuditLog SET Entity = 'x'")).hasMessageContaining("append-only");
        assertThatThrownBy(() -> jdbc.update("DELETE FROM AuditLog")).hasMessageContaining("append-only");
    }
}
