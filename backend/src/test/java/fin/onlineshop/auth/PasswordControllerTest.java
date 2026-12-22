package fin.onlineshop.auth;

import fin.onlineshop.TestcontainersConfiguration;
import fin.onlineshop.mail.Email;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@RecordApplicationEvents
@Import(TestcontainersConfiguration.class)
@ExtendWith(OutputCaptureExtension.class)
class PasswordControllerTest {

    private static final String PASSWORD = "dugackaLozinka1";
    private static final String NEW_PASSWORD = "novaLozinka123";
    private static final String INVALID_LINK = "Link nije ispravan ili je istekao!";

    @Autowired
    MockMvc mvc;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    ApplicationEvents events;

    private static String newEmail()
    {
        return "lozinka-" + UUID.randomUUID() + "@test.rs";
    }

    private ResultActions send(MockHttpServletRequestBuilder builder, String json) throws Exception
    {
        return mvc.perform(builder.with(csrf()).contentType(MediaType.APPLICATION_JSON).content(json));
    }

    private MockHttpSession register(String email) throws Exception
    {
        return (MockHttpSession) send(post("/api/auth/register"),
                "{\"firstName\":\"Ana\",\"lastName\":\"Anić\",\"email\":\"" + email + "\",\"password\":\"" + PASSWORD + "\"}")
                .andExpect(status().isCreated())
                .andReturn().getRequest().getSession(false);
    }

    private ResultActions login(String email, String password) throws Exception
    {
        return send(post("/api/auth/login"), "{\"email\":\"" + email + "\",\"password\":\"" + password + "\"}");
    }

    private MockHttpSession loginSession(String email, String password) throws Exception
    {
        return (MockHttpSession) login(email, password).andExpect(status().isOk()).andReturn().getRequest().getSession(false);
    }

    private void requestReset(String email) throws Exception
    {
        send(post("/api/auth/password-reset/request"), "{\"email\":\"" + email + "\"}")
                .andExpect(status().isNoContent());
    }

    private ResultActions confirm(String token, String newPassword) throws Exception
    {
        return send(post("/api/auth/password-reset/confirm"), "{\"token\":\"" + token + "\",\"newPassword\":\"" + newPassword + "\"}");
    }

    private static String linkToken(CapturedOutput output, String email)
    {
        Matcher m = Pattern.compile(Pattern.quote(email) + "\\): \\S*/reset-lozinke\\?token=([A-Za-z0-9_-]{43})").matcher(output.getOut());
        String token = null;
        while (m.find())
        {
            token = m.group(1);
        }
        assertThat(token).as("link za " + email + " nije u logu").isNotNull();
        return token;
    }

    @Test
    void resetFlowChangesPasswordOnceAndLogsOutOtherSessions(CapturedOutput output) throws Exception
    {
        String email = newEmail();
        MockHttpSession oldSession = register(email);

        requestReset(" " + email.toUpperCase() + " ");
        String token = linkToken(output, email);
        assertThat(output.getOut()).contains("/reset-lozinke?token=" + token);

        confirm(token, NEW_PASSWORD).andExpect(status().isNoContent());

        mvc.perform(get("/api/auth/me").session(oldSession)).andExpect(status().isNoContent());

        login(email, PASSWORD).andExpect(status().isUnauthorized());
        login(email, NEW_PASSWORD).andExpect(status().isOk());

        confirm(token, "trecaLozinka123")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(INVALID_LINK));
        login(email, NEW_PASSWORD).andExpect(status().isOk());
    }

    @Test
    void unknownEmailGetsSameAnswerAndNoLink(CapturedOutput output) throws Exception
    {
        String email = newEmail();
        requestReset(email);
        assertThat(output.getOut()).doesNotContain(email);

        String inactive = newEmail();
        register(inactive);
        jdbc.update("UPDATE UserAccount SET Active = FALSE WHERE Email = ?", inactive);
        requestReset(inactive);
        assertThat(output.getOut()).doesNotContain("(" + inactive + ")");

        send(post("/api/auth/password-reset/request"), "{\"email\":\"\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.email").exists());
    }

    @Test
    void badExpiredAndReplacedLinksAreRejected(CapturedOutput output) throws Exception
    {
        confirm("a".repeat(43), NEW_PASSWORD).andExpect(status().isBadRequest()).andExpect(jsonPath("$.message").value(INVALID_LINK));
        confirm("abc", NEW_PASSWORD).andExpect(status().isBadRequest()).andExpect(jsonPath("$.message").value(INVALID_LINK));
        send(post("/api/auth/password-reset/confirm"), "{\"newPassword\":\"" + NEW_PASSWORD + "\"}")
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.message").value(INVALID_LINK));

        String email = newEmail();
        register(email);

        requestReset(email);
        String expired = linkToken(output, email);
        jdbc.update("UPDATE PasswordResetToken t JOIN UserAccount u ON u.Id = t.UserAccountId SET t.ExpiresAt = '2000-01-01' WHERE u.Email = ?", email);
        confirm(expired, NEW_PASSWORD).andExpect(status().isBadRequest()).andExpect(jsonPath("$.message").value(INVALID_LINK));

        requestReset(email);
        String first = linkToken(output, email);
        requestReset(email);
        String second = linkToken(output, email);
        assertThat(second).isNotEqualTo(first);
        confirm(first, NEW_PASSWORD).andExpect(status().isBadRequest()).andExpect(jsonPath("$.message").value(INVALID_LINK));

        confirm(second, "kratka").andExpect(status().isBadRequest()).andExpect(jsonPath("$.fields.newPassword").exists());
        confirm(second, "š".repeat(40)).andExpect(status().isBadRequest()).andExpect(jsonPath("$.fields.newPassword").value("Lozinka je predugačka!"));
        login(email, PASSWORD).andExpect(status().isOk());

        confirm(second, NEW_PASSWORD).andExpect(status().isNoContent());
        login(email, NEW_PASSWORD).andExpect(status().isOk());
    }

    @Test
    void changePasswordNeedsCurrentPasswordAndKeepsOnlyThisSession() throws Exception
    {
        mvc.perform(put("/api/account/password").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"currentPassword\":\"" + PASSWORD + "\",\"newPassword\":\"" + NEW_PASSWORD + "\"}"))
                .andExpect(status().isUnauthorized());

        String email = newEmail();
        MockHttpSession session = register(email);
        MockHttpSession otherDevice = loginSession(email, PASSWORD);

        send(put("/api/account/password").session(session), "{\"currentPassword\":\"pogresnaLozinka1\",\"newPassword\":\"" + NEW_PASSWORD + "\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.currentPassword").value("Trenutna lozinka nije tačna!"));
        send(put("/api/account/password").session(session), "{\"currentPassword\":\"" + PASSWORD + "\",\"newPassword\":\"kratka\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.newPassword").exists());
        login(email, PASSWORD).andExpect(status().isOk());

        MockHttpSession changed = (MockHttpSession) send(put("/api/account/password").session(session),
                        "{\"currentPassword\":\"" + PASSWORD + "\",\"newPassword\":\"" + NEW_PASSWORD + "\"}")
                .andExpect(status().isNoContent())
                .andReturn().getRequest().getSession(false);

        mvc.perform(get("/api/auth/me").session(changed)).andExpect(status().isOk()).andExpect(jsonPath("$.email").value(email));
        mvc.perform(get("/api/auth/me").session(otherDevice)).andExpect(status().isNoContent());

        login(email, PASSWORD).andExpect(status().isUnauthorized());
        login(email, NEW_PASSWORD).andExpect(status().isOk());
    }

    @Test
    void deactivatedAccountLosesSessionImmediately() throws Exception
    {
        String email = newEmail();
        MockHttpSession session = register(email);
        mvc.perform(get("/api/auth/me").session(session)).andExpect(status().isOk());

        jdbc.update("UPDATE UserAccount SET Active = FALSE WHERE Email = ?", email);

        mvc.perform(get("/api/auth/me").session(session)).andExpect(status().isNoContent());
        mvc.perform(get("/api/orders").session(session)).andExpect(status().isUnauthorized());
    }

    @Test
    void guessingCurrentPasswordIsSlowedDown() throws Exception
    {
        MockHttpSession session = register(newEmail());
        for (int i = 0; i < 5; i++)
        {
            send(put("/api/account/password").session(session), "{\"currentPassword\":\"pogresnaLozinka1\",\"newPassword\":\"" + NEW_PASSWORD + "\"}")
                    .andExpect(status().isBadRequest());
        }
        send(put("/api/account/password").session(session), "{\"currentPassword\":\"" + PASSWORD + "\",\"newPassword\":\"" + NEW_PASSWORD + "\"}")
                .andExpect(status().isTooManyRequests());
    }

    @Test
    void linkIsSentByEmail() throws Exception
    {
        String email = newEmail();
        register(email);
        requestReset(email);

        Email sent = events.stream(Email.class).findFirst().orElseThrow();
        assertThat(sent.to()).isEqualTo(email);
        Matcher link = Pattern.compile("/reset-lozinke\\?token=([A-Za-z0-9_-]{43})\\n").matcher(sent.text());
        assertThat(link.find()).isTrue();

        send(post("/api/auth/password-reset/confirm"), "{\"token\":\"" + link.group(1) + "\",\"newPassword\":\"" + NEW_PASSWORD + "\"}")
                .andExpect(status().isNoContent());
        login(email, NEW_PASSWORD).andExpect(status().isOk());
    }

    @Test
    void unknownEmailGetsNothing() throws Exception
    {
        requestReset(newEmail());
        assertThat(events.stream(Email.class)).isEmpty();
    }

    @Test
    void inboxCannotBeFlooded() throws Exception
    {
        String email = newEmail();
        register(email);
        for (int i = 0; i < 12; i++)
        {
            requestReset(email);
        }
        assertThat(events.stream(Email.class)).hasSize(5);
    }
}
