package fin.onlineshop.auth;

import fin.onlineshop.TestcontainersConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.transaction.annotation.Transactional;

import java.net.URI;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = "shop.two-factor.required=true")
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@Transactional
class TwoFactorRequiredTest extends TwoFactorTestBase {

    @Test
    void adminWithoutTwoFactorCanOnlyEnableIt() throws Exception
    {
        MockHttpSession session = admin();
        send("GET", "/api/admin/users", "", session).andExpect(status().isForbidden()).andExpect(jsonPath("$.message").value("Prvo uključite dvofaktorsku prijavu!"));
        send("GET", "/api/moderator/orders", "", session).andExpect(status().isForbidden());
        mvc.perform(get(URI.create("/api/%61dmin/users")).session(session)).andExpect(status().isForbidden());
        send("GET", "/api/admin/2fa", "", session).andExpect(status().isOk()).andExpect(jsonPath("$.required").value(true));

        enable(session);
        send("GET", "/api/admin/users", "", session).andExpect(status().isOk());
        send("GET", "/api/moderator/orders", "", session).andExpect(status().isOk());
    }

    @Test
    void moderatorIsNotAffected() throws Exception
    {
        admin();
        sql("UPDATE UserAccount SET Role = 'MODERATOR' WHERE Id = ?");
        MockHttpSession moderator = sessionOf(login(PASSWORD));
        send("GET", "/api/moderator/orders", "", moderator).andExpect(status().isOk());
        send("GET", "/api/admin/users", "", moderator).andExpect(status().isForbidden()).andExpect(jsonPath("$.message").value("Nemate pravo pristupa!"));
    }
}
