package fin.onlineshop.auth;

import fin.onlineshop.TestcontainersConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@Transactional
class TwoFactorLoginTest extends TwoFactorTestBase {

    private MockHttpSession firstStep() throws Exception
    {
        return sessionOf(login(PASSWORD).andExpect(status().isAccepted()));
    }

    @Test
    void passwordAloneDoesNotLogIn() throws Exception
    {
        enable(admin());
        int before = audited("LOGIN_SUCCESS");
        MockHttpSession pending = sessionOf(login(PASSWORD)
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.twoFactorRequired").value(true))
                .andExpect(jsonPath("$.id").doesNotExist())
                .andExpect(header().stringValues("Set-Cookie", not(hasItem(startsWith("KNOWN_DEVICE_"))))));

        send("GET", "/api/auth/me", "", pending).andExpect(status().isNoContent());
        send("GET", "/api/admin/users", "", pending).andExpect(status().isUnauthorized());
        assertThat(audited("LOGIN_SUCCESS")).isEqualTo(before);
    }

    @Test
    void codeFinishesLoginAndCannotBeReused() throws Exception
    {
        enable(admin());
        String code = totp(1);
        MockHttpSession session = firstStep();
        String pendingId = session.getId();
        send("POST", "/api/auth/login/2fa", code(code), session)
                .andExpect(status().isOk()).andExpect(jsonPath("$.email").value(email)).andExpect(jsonPath("$.role").value("ADMIN"));
        assertThat(session.getId()).isNotEqualTo(pendingId);
        send("GET", "/api/admin/users", "", session).andExpect(status().isOk());
        send("POST", "/api/auth/login/2fa", code(code), session).andExpect(status().isUnauthorized());

        send("POST", "/api/auth/login/2fa", code(code), firstStep()).andExpect(status().isBadRequest()).andExpect(jsonPath("$.fields.code").exists());
        assertThat(audited("TWO_FACTOR_FAILED")).isEqualTo(1);
    }

    @Test
    void backupCodeWorksOnce() throws Exception
    {
        List<String> codes = enable(admin());
        MockHttpSession session = firstStep();
        send("POST", "/api/auth/login/2fa", code(codes.get(3)), session).andExpect(status().isOk());
        send("GET", "/api/admin/2fa", "", session).andExpect(jsonPath("$.backupCodesLeft").value(9));
        send("POST", "/api/auth/login/2fa", code(codes.get(3)), firstStep()).andExpect(status().isBadRequest());
        assertThat(audited("BACKUP_CODE_USED")).isEqualTo(1);
    }

    @Test
    void secondStepNeedsFirstStep() throws Exception
    {
        List<String> codes = enable(admin());
        send("POST", "/api/auth/login/2fa", code(codes.get(0)), null).andExpect(status().isUnauthorized());
        login("pogresnaLozinka1").andExpect(status().isUnauthorized());

        MockHttpSession pending = firstStep();
        sql("UPDATE UserAccount SET PasswordHash = CONCAT(PasswordHash, 'x') WHERE Id = ?");
        send("POST", "/api/auth/login/2fa", code(codes.get(0)), pending).andExpect(status().isUnauthorized());
    }

    @Test
    void guessingCodesIsSlowedDownEvenWithNewSessions() throws Exception
    {
        List<String> codes = enable(admin());
        for (int i = 0; i < 5; i++)
        {
            send("POST", "/api/auth/login/2fa", code("ABCD-ABCD-ABC" + (i + 2)), firstStep()).andExpect(status().isBadRequest());
        }
        send("POST", "/api/auth/login/2fa", code(codes.get(0)), firstStep()).andExpect(status().isTooManyRequests()).andExpect(header().exists("Retry-After"));
    }

    @Test
    void onlyAdminsAreAskedForCode() throws Exception
    {
        enable(admin());
        sql("UPDATE UserAccount SET Role = 'CUSTOMER' WHERE Id = ?");
        login(PASSWORD).andExpect(status().isOk());
    }
}
