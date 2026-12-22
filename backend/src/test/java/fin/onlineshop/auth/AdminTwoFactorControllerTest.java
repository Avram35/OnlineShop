package fin.onlineshop.auth;

import com.jayway.jsonpath.JsonPath;
import fin.onlineshop.TestcontainersConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@Transactional
class AdminTwoFactorControllerTest extends TwoFactorTestBase {

    @Test
    void setupNeedsPasswordAndStoresEncryptedSecret() throws Exception
    {
        MockHttpSession session = admin();
        send("POST", "/api/admin/2fa/setup", "{\"password\":\"pogresna\"}", session)
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.fields.password").exists());

        String body = send("POST", "/api/admin/2fa/setup", "{\"password\":\"" + PASSWORD + "\"}", session)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.otpauthUri").value(containsString("otpauth://totp/OnlineShop:")))
                .andReturn().getResponse().getContentAsString();
        String secret = JsonPath.read(body, "$.secret");
        entityManager.flush();
        assertThat(secret).hasSize(32);
        assertThat(jdbc.queryForObject("SELECT TotpSecret FROM UserAccount WHERE Id = ?", String.class, id)).doesNotContain(secret);

        send("GET", "/api/admin/2fa", "", session).andExpect(jsonPath("$.enabled").value(false)).andExpect(jsonPath("$.backupCodesLeft").value(0));
    }

    @Test
    void enableNeedsValidCodeAndReturnsBackupCodesOnce() throws Exception
    {
        MockHttpSession session = admin();
        send("POST", "/api/admin/2fa/enable", code("123456"), session).andExpect(status().isConflict());
        setup(session);
        send("POST", "/api/admin/2fa/enable", code("abc"), session).andExpect(status().isBadRequest()).andExpect(jsonPath("$.fields.code").exists());

        List<String> codes = enable(session);
        assertThat(codes).hasSize(10).doesNotHaveDuplicates().allMatch(c -> c.matches("[A-Z2-9]{4}-[A-Z2-9]{4}-[A-Z2-9]{4}"));
        assertThat(jdbc.queryForList("SELECT CodeHash FROM BackupCode WHERE UserAccountId = ?", String.class, id)).hasSize(10).doesNotContainAnyElementsOf(codes);
        assertThat(audited("TWO_FACTOR_ENABLED")).isEqualTo(1);

        send("GET", "/api/admin/2fa", "", session).andExpect(jsonPath("$.enabled").value(true)).andExpect(jsonPath("$.backupCodesLeft").value(10));
        send("POST", "/api/admin/2fa/setup", "{\"password\":\"" + PASSWORD + "\"}", session).andExpect(status().isConflict());
    }

    @Test
    void enablingLogsOutOtherSessions() throws Exception
    {
        MockHttpSession other = admin();
        MockHttpSession session = sessionOf(login(PASSWORD));
        send("GET", "/api/admin/2fa", "", other).andExpect(status().isOk());

        enable(session);
        send("GET", "/api/admin/2fa", "", session).andExpect(status().isOk());
        send("GET", "/api/admin/2fa", "", other).andExpect(status().isUnauthorized());
    }

    @Test
    void newBackupCodesReplaceOldOnes() throws Exception
    {
        MockHttpSession session = admin();
        List<String> old = enable(session);
        send("POST", "/api/admin/2fa/backup-codes", confirm("pogresna", old.get(0)), session).andExpect(status().isBadRequest());

        String body = send("POST", "/api/admin/2fa/backup-codes", confirm(PASSWORD, totp(1)), session).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        List<String> fresh = JsonPath.read(body, "$.backupCodes");
        assertThat(fresh).hasSize(10).doesNotContainAnyElementsOf(old);

        send("POST", "/api/admin/2fa/disable", confirm(PASSWORD, old.get(0)), session).andExpect(status().isBadRequest());
        send("POST", "/api/admin/2fa/disable", confirm(PASSWORD, fresh.get(0).toLowerCase().replace("-", " ")), session).andExpect(status().isNoContent());
        assertThat(audited("BACKUP_CODE_USED")).isEqualTo(1);
    }

    @Test
    void disableRemovesSecretAndCodes() throws Exception
    {
        MockHttpSession session = admin();
        List<String> codes = enable(session);
        send("POST", "/api/admin/2fa/disable", confirm(PASSWORD, codes.get(0)), session).andExpect(status().isNoContent());

        entityManager.flush();
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM UserAccount WHERE Id = ? AND TotpSecret IS NULL AND TotpEnabled = FALSE", Integer.class, id)).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM BackupCode WHERE UserAccountId = ?", Integer.class, id)).isZero();
        assertThat(audited("TWO_FACTOR_DISABLED")).isEqualTo(1);
        send("GET", "/api/admin/2fa", "", session).andExpect(status().isOk()).andExpect(jsonPath("$.enabled").value(false));
    }

    @Test
    void repeatedWrongPasswordsAreSlowedDown() throws Exception
    {
        MockHttpSession session = admin();
        for (int i = 0; i < 5; i++)
        {
            send("POST", "/api/admin/2fa/setup", "{\"password\":\"pogresna\"}", session).andExpect(status().isBadRequest());
        }
        send("POST", "/api/admin/2fa/setup", "{\"password\":\"" + PASSWORD + "\"}", session).andExpect(status().isTooManyRequests());
    }
}
