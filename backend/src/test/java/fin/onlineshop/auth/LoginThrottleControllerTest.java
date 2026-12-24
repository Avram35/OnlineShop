package fin.onlineshop.auth;

import fin.onlineshop.TestcontainersConfiguration;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.util.Arrays;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class LoginThrottleControllerTest {

    private static final String PASSWORD = "dugackaLozinka1";
    private static final String WRONG = "pogresnaLozinka1";

    @Autowired
    MockMvc mvc;

    private int nextIp = 1;

    private static String newEmail()
    {
        return "usporen-" + UUID.randomUUID() + "@test.rs";
    }

    private Cookie register(String email) throws Exception
    {
        return deviceCookie(mvc.perform(post("/api/auth/register").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"firstName\":\"Ana\",\"lastName\":\"Test\",\"email\":\"" + email + "\",\"password\":\"" + PASSWORD + "\"}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse());
    }

    private static Cookie deviceCookie(MockHttpServletResponse response)
    {
        Cookie cookie = Arrays.stream(response.getCookies()).filter(c -> c.getName().startsWith("KNOWN_DEVICE_")).findFirst().orElseThrow();
        assertThat(cookie.isHttpOnly()).isTrue();
        assertThat(cookie.getSecure()).isTrue();
        return new Cookie(cookie.getName(), cookie.getValue());
    }

    private ResultActions login(String email, String password, Cookie device) throws Exception
    {
        String ip = "10.1.0." + nextIp++;
        var request = post("/api/auth/login").with(csrf()).with(r -> { r.setRemoteAddr(ip); return r; })
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + email + "\",\"password\":\"" + password + "\"}");
        return mvc.perform(device == null ? request : request.cookie(device));
    }

    private void block(String email, Cookie device) throws Exception
    {
        for (int i = 0; i < 5; i++)
        {
            login(email, WRONG, device).andExpect(status().isUnauthorized());
        }
        login(email, PASSWORD, device)
                .andExpect(status().isTooManyRequests())
                .andExpect(header().exists("Retry-After"))
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.startsWith("Previše pokušaja.")));
    }

    @Test
    void accountIsSlowedDownAcrossAddressesButOwnerDeviceIsNot() throws Exception
    {
        String email = newEmail();
        Cookie owner = register(email);

        block(email, null);
        login(email.toUpperCase(), PASSWORD, null).andExpect(status().isTooManyRequests());

        login(email, PASSWORD, owner).andExpect(status().isOk());
        login(email, PASSWORD, null).andExpect(status().isTooManyRequests());
        login(newEmail(), WRONG, null).andExpect(status().isUnauthorized());
    }

    @Test
    void unknownEmailIsSlowedDownTheSameWay() throws Exception
    {
        block(newEmail(), null);
    }

    @Test
    void ownerDeviceHasItsOwnLimit() throws Exception
    {
        String email = newEmail();
        Cookie owner = register(email);

        block(email, owner);
        login(email, PASSWORD, null).andExpect(status().isOk());
    }

    @Test
    void forgedOrForeignDeviceCookieDoesNotHelp() throws Exception
    {
        String email = newEmail();
        Cookie owner = register(email);
        Cookie other = register(newEmail());
        block(email, null);

        String[] parts = owner.getValue().split("\\.");
        for (String value : new String[] {
                other.getValue(),
                "A".repeat(43) + "." + parts[1] + "." + parts[2],
                parts[0] + "." + (Long.parseLong(parts[1]) + 1) + "." + parts[2],
                parts[0] + "." + parts[1] + ".",
                "nesto" })
        {
            login(email, PASSWORD, new Cookie(owner.getName(), value)).andExpect(status().isTooManyRequests());
        }
    }

    @Test
    void tooLongInputIsRejected() throws Exception
    {
        login("a".repeat(250) + "@test.rs", PASSWORD, null)
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.fields.email").exists());
        login(newEmail(), "a".repeat(73), null)
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.fields.password").exists());
    }
}
