package fin.onlineshop.auth;

import com.jayway.jsonpath.JsonPath;
import fin.onlineshop.auth.security.Totp;
import fin.onlineshop.auth.security.TotpSecretCipher;
import jakarta.persistence.EntityManager;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

public abstract class TwoFactorTestBase {

    protected static final String PASSWORD = "dugackaLozinka1";

    @Autowired
    protected MockMvc mvc;

    @Autowired
    protected JdbcTemplate jdbc;

    @Autowired
    protected EntityManager entityManager;

    @Autowired
    protected TotpSecretCipher cipher;

    protected final String email = "2fa-" + UUID.randomUUID() + "@test.rs";
    protected long id;

    protected ResultActions send(String method, String path, String json, MockHttpSession session) throws Exception
    {
        var builder = request(HttpMethod.valueOf(method), path).with(csrf()).contentType(MediaType.APPLICATION_JSON).content(json);
        return mvc.perform(session == null ? builder : builder.session(session));
    }

    protected ResultActions login(String password) throws Exception
    {
        return send("POST", "/api/auth/login", "{\"email\":\"" + email + "\",\"password\":\"" + password + "\"}", null);
    }

    protected static MockHttpSession sessionOf(ResultActions result)
    {
        return (MockHttpSession) result.andReturn().getRequest().getSession(false);
    }

    protected MockHttpSession admin() throws Exception
    {
        String body = send("POST", "/api/auth/register", "{\"firstName\":\"Ana\",\"lastName\":\"Test\",\"email\":\"" + email + "\",\"password\":\"" + PASSWORD + "\"}", null)
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        id = ((Number) JsonPath.read(body, "$.id")).longValue();
        sql("UPDATE UserAccount SET Role = 'ADMIN' WHERE Id = ?");
        return sessionOf(login(PASSWORD).andExpect(status().isOk()));
    }

    protected void sql(String update)
    {
        entityManager.flush();
        jdbc.update(update, id);
        entityManager.clear();
    }

    protected void setup(MockHttpSession session) throws Exception
    {
        send("POST", "/api/admin/2fa/setup", "{\"password\":\"" + PASSWORD + "\"}", session).andExpect(status().isOk());
    }

    protected List<String> enable(MockHttpSession session) throws Exception
    {
        setup(session);
        String body = send("POST", "/api/admin/2fa/enable", code(totp(0)), session).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.backupCodes");
    }

    protected String totp(int stepOffset) throws Exception
    {
        entityManager.flush();
        String stored = jdbc.queryForObject("SELECT TotpSecret FROM UserAccount WHERE Id = ?", String.class, id);
        return Totp.code(cipher.decrypt(stored, id), Totp.stepAt(Instant.now()) + stepOffset);
    }

    protected static String code(String code)
    {
        return "{\"code\":\"" + code + "\"}";
    }

    protected static String confirm(String password, String code)
    {
        return "{\"password\":\"" + password + "\",\"code\":\"" + code + "\"}";
    }

    protected int audited(String action)
    {
        entityManager.flush();
        return jdbc.queryForObject("SELECT COUNT(*) FROM AuditLog WHERE Action = ? AND Entity = ?", Integer.class, action, "UserAccount#" + id);
    }
}
