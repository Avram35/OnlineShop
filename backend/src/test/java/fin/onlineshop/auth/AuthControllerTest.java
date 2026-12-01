package fin.onlineshop.auth;

import fin.onlineshop.TestcontainersConfiguration;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.UUID;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// registracija -> me -> odjava -> prijava, plus greske i CSRF.
// Sveze okruzenje i prvi test prvi: csrf() iz spring-security-test trajno menja CSRF repozitorijum u filteru,
// pa posle bilo kog testa koji ga koristi pravi kolacic XSRF-TOKEN vise ne bi stizao.
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@DirtiesContext(classMode = DirtiesContext.ClassMode.BEFORE_CLASS)
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class AuthControllerTest {

    private static final String PASSWORD = "dugackaLozinka1";

    @Autowired
    MockMvc mvc;

    // svaki test svoj email, jer svi testovi dele istu bazu
    private static String newEmail() 
    {
        return "kupac-" + UUID.randomUUID() + "@test.rs";
    }

    private static String registerJson(String email, String password) 
    {
        return """
                {"firstName":"Ana","lastName":"Anić","email":"%s","password":"%s"}
                """.formatted(email, password);
    }

    private static String loginJson(String email, String password) 
    {
        return """
                {"email":"%s","password":"%s"}
                """.formatted(email, password);
    }

    private MvcResult register(String email) throws Exception 
    {
        return mvc.perform(post("/api/auth/register").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(registerJson(email, PASSWORD)))
                .andExpect(status().isCreated())
                .andReturn();
    }

    @Test
    @Order(1)
    void firstGetSendsCsrfCookieAndAnonymousMeIs401() throws Exception 
    {
        mvc.perform(get("/api/auth/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Niste prijavljeni!"))
                .andExpect(cookie().exists("XSRF-TOKEN"));
    }

    @Test
    void registerMeLogoutLogin() throws Exception 
    {
        String email = newEmail();

        // registracija: 201, uloga uvek CUSTOMER, korisnik je odmah prijavljen
        MvcResult registered = mvc.perform(post("/api/auth/register").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(registerJson(email, PASSWORD)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.email").value(email))
                .andExpect(jsonPath("$.firstName").value("Ana"))
                .andExpect(jsonPath("$.role").value("CUSTOMER"))
                .andExpect(jsonPath("$.passwordHash").doesNotExist())
                .andReturn();
        MockHttpSession session = (MockHttpSession) registered.getRequest().getSession(false);

        mvc.perform(get("/api/auth/me").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(email));

        // odjava: 204, posle toga ista sesija vise ne vazi
        mvc.perform(post("/api/auth/logout").with(csrf()).session(session))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/auth/me").session(session))
                .andExpect(status().isUnauthorized());

        // prijava; email sa velikim slovima i razmakom je isti nalog
        MvcResult loggedIn = mvc.perform(post("/api/auth/login").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginJson("  " + email.toUpperCase() + " ", PASSWORD)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(email))
                .andReturn();
        MockHttpSession newSession = (MockHttpSession) loggedIn.getRequest().getSession(false);

        mvc.perform(get("/api/auth/me").session(newSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("CUSTOMER"));
    }

    @Test
    void wrongPasswordAndUnknownEmailGiveSameAnswer() throws Exception 
    {
        String email = newEmail();
        register(email);

        mvc.perform(post("/api/auth/login").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginJson(email, "pogresnaLozinka1")))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Pogrešan email ili lozinka!"));

        mvc.perform(post("/api/auth/login").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginJson(newEmail(), PASSWORD)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Pogrešan email ili lozinka!"));
    }

    @Test
    void sameEmailTwiceIs409EvenWithDifferentCase() throws Exception 
    {
        String email = newEmail();
        register(email);

        mvc.perform(post("/api/auth/register").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(registerJson(email.toUpperCase(), PASSWORD)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.fields.email").exists());
    }

    @Test
    void invalidDataIs400WithFields() throws Exception 
    {
        mvc.perform(post("/api/auth/register").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(registerJson("nije-email", "kratka")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Proverite unete podatke!"))
                .andExpect(jsonPath("$.fields.email").exists())
                .andExpect(jsonPath("$.fields.password").exists());
    }

    @Test
    void postWithoutCsrfTokenIs403() throws Exception 
    {
        mvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(registerJson(newEmail(), PASSWORD)))
                .andExpect(status().isForbidden());
    }

    @Test
    void adminPathsAreClosed() throws Exception 
    {
        // gost: 401
        mvc.perform(get("/api/admin/users"))
                .andExpect(status().isUnauthorized());

        // kupac: 403
        MockHttpSession session = (MockHttpSession) register(newEmail()).getRequest().getSession(false);
        mvc.perform(get("/api/admin/users").session(session))
                .andExpect(status().isForbidden());
    }
}
