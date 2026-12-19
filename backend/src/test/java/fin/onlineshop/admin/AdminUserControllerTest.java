package fin.onlineshop.admin;

import com.jayway.jsonpath.JsonPath;
import fin.onlineshop.TestcontainersConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.is;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// ista korisnika, uloge, deaktivacija, poslednji administrator.
// @Transactional: posle svakog testa sve se vraca, pa ostali testovi ne vide ove korisnike.
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@Transactional
class AdminUserControllerTest {

    private static final RequestPostProcessor ADMIN = user("admin@test.rs").roles("ADMIN");
    private static final String PASSWORD = "dugackaLozinka1";

    @Autowired
    MockMvc mvc;

    @Autowired
    JdbcTemplate jdbc;

    // korisnik upisan direktno u bazu; vraca Id
    private long insertUser(String firstName, String email, String role, boolean active)
    {
        jdbc.update("INSERT INTO UserAccount (Email, PasswordHash, FirstName, LastName, Role, Active) VALUES (?, 'x', ?, 'Test', ?, ?)",
                email, firstName, role, active);
        return jdbc.queryForObject("SELECT Id FROM UserAccount WHERE Email = ?", Long.class, email);
    }

    private ResultActions adminPut(String path, String json) throws Exception
    {
        return mvc.perform(MockMvcRequestBuilders.put(path)
                .with(ADMIN).with(csrf()).contentType(MediaType.APPLICATION_JSON).content(json));
    }

    private ResultActions login(String email) throws Exception
    {
        return mvc.perform(post("/api/auth/login").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + email + "\",\"password\":\"" + PASSWORD + "\"}"));
    }

    @Test
    void listSearchesFiltersAndNeverShowsPassword() throws Exception
    {
        String tag = UUID.randomUUID().toString().substring(0, 8);
        long ana = insertUser("Ana" + tag, "ana-" + tag + "@test.rs", "CUSTOMER", true);
        long marko = insertUser("Marko", "marko-" + tag + "@test.rs", "MODERATOR", true);
        long jovan = insertUser("Jovan", "jovan-" + tag + "@test.rs", "CUSTOMER", false);

        // q po imenu ili emailu, najnoviji prvi
        mvc.perform(get("/api/admin/users").param("q", tag.toUpperCase()).with(ADMIN))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[*].id").value(contains((int) jovan, (int) marko, (int) ana)))
                .andExpect(jsonPath("$.totalItems").value(3))
                .andExpect(jsonPath("$.size").value(20))
                .andExpect(jsonPath("$.items[0].email").value("jovan-" + tag + "@test.rs"))
                .andExpect(jsonPath("$.items[0].active").value(false))
                .andExpect(jsonPath("$.items[0].passwordHash").doesNotExist());

        mvc.perform(get("/api/admin/users").param("q", tag).param("role", "MODERATOR").with(ADMIN))
                .andExpect(jsonPath("$.items[*].id").value(contains((int) marko)));
        mvc.perform(get("/api/admin/users").param("q", tag).param("active", "false").with(ADMIN))
                .andExpect(jsonPath("$.items[*].id").value(contains((int) jovan)));
        mvc.perform(get("/api/admin/users").param("role", "ADMIN").with(ADMIN))
                .andExpect(jsonPath("$.items[*].role").value(everyItem(is("ADMIN"))));

        // % je obican znak, ne "sve"
        mvc.perform(get("/api/admin/users").param("q", "%").with(ADMIN))
                .andExpect(jsonPath("$.totalItems").value(0));

        // najvise 50 po strani; nepoznata uloga 400
        mvc.perform(get("/api/admin/users").param("size", "500").with(ADMIN))
                .andExpect(jsonPath("$.size").value(50));
        mvc.perform(get("/api/admin/users").param("role", "BOSS").with(ADMIN))
                .andExpect(status().isBadRequest());
    }

    @Test
    void roleChangeAndDeactivationLogUserOut() throws Exception
    {
        String email = "korisnik-" + UUID.randomUUID() + "@test.rs";
        String registered = mvc.perform(post("/api/auth/register").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"firstName\":\"Ana\",\"lastName\":\"Anić\",\"email\":\"" + email + "\",\"password\":\"" + PASSWORD + "\"}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        long id = ((Number) JsonPath.read(registered, "$.id")).longValue();
        MockHttpSession session = (MockHttpSession) login(email).andReturn().getRequest().getSession(false);

        adminPut("/api/admin/users/" + id + "/role", "{\"role\":\"MODERATOR\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id))
                .andExpect(jsonPath("$.role").value("MODERATOR"))
                .andExpect(jsonPath("$.active").value(true));

        // stara sesija vise ne vazi; nova uloga vazi od sledece prijave
        mvc.perform(get("/api/auth/me").session(session)).andExpect(status().isUnauthorized());
        MockHttpSession moderator = (MockHttpSession) login(email).andExpect(jsonPath("$.role").value("MODERATOR")).andReturn().getRequest().getSession(false);
        mvc.perform(get("/api/moderator/orders").session(moderator)).andExpect(status().isOk());

        // deaktiviran: sesija pada odmah, prijava ne prolazi
        adminPut("/api/admin/users/" + id + "/active", "{\"active\":false}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.active").value(false));
        mvc.perform(get("/api/moderator/orders").session(moderator)).andExpect(status().isUnauthorized());
        login(email).andExpect(status().isUnauthorized()).andExpect(jsonPath("$.message").value("Pogrešan email ili lozinka!"));

        adminPut("/api/admin/users/" + id + "/active", "{\"active\":true}").andExpect(status().isOk());
        login(email).andExpect(status().isOk());
    }

    @Test
    void badRequestsAndUnknownUser() throws Exception
    {
        long id = insertUser("Pera", "pera-" + UUID.randomUUID() + "@test.rs", "CUSTOMER", true);

        adminPut("/api/admin/users/" + id + "/role", "{\"role\":\"BOSS\"}").andExpect(status().isBadRequest());
        adminPut("/api/admin/users/" + id + "/role", "{}").andExpect(status().isBadRequest()).andExpect(jsonPath("$.fields.role").exists());
        adminPut("/api/admin/users/" + id + "/active", "{}").andExpect(status().isBadRequest()).andExpect(jsonPath("$.fields.active").exists());
        adminPut("/api/admin/users/abc/role", "{\"role\":\"CUSTOMER\"}").andExpect(status().isBadRequest());

        adminPut("/api/admin/users/999999999/role", "{\"role\":\"CUSTOMER\"}")
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Korisnik ne postoji!"));

        // kupac i moderator ne smeju
        mvc.perform(get("/api/admin/users").with(user("k@test.rs").roles("CUSTOMER"))).andExpect(status().isForbidden());
        mvc.perform(MockMvcRequestBuilders.put("/api/admin/users/" + id + "/role")
                        .with(user("m@test.rs").roles("MODERATOR")).with(csrf()).contentType(MediaType.APPLICATION_JSON).content("{\"role\":\"ADMIN\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void lastActiveAdminCannotBeRemoved() throws Exception
    {
        // u ovom testu (vraca se posle) nema drugih administratora
        jdbc.update("UPDATE UserAccount SET Role = 'CUSTOMER' WHERE Role = 'ADMIN'");
        String tag = UUID.randomUUID().toString();
        long first = insertUser("Prvi", "admin1-" + tag + "@test.rs", "ADMIN", true);

        adminPut("/api/admin/users/" + first + "/role", "{\"role\":\"MODERATOR\"}")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Mora ostati bar jedan aktivan administrator!"));
        adminPut("/api/admin/users/" + first + "/active", "{\"active\":false}").andExpect(status().isConflict());
        adminPut("/api/admin/users/" + first + "/role", "{\"role\":\"ADMIN\"}").andExpect(status().isOk()); // ista uloga je u redu

        // neaktivan admin se ne racuna
        long inactive = insertUser("Neaktivan", "admin0-" + tag + "@test.rs", "ADMIN", false);
        adminPut("/api/admin/users/" + first + "/active", "{\"active\":false}").andExpect(status().isConflict());

        // sa drugim aktivnim adminom prvi sme da se skine, a onda drugi ne sme
        long second = insertUser("Drugi", "admin2-" + tag + "@test.rs", "ADMIN", true);
        adminPut("/api/admin/users/" + first + "/role", "{\"role\":\"CUSTOMER\"}").andExpect(status().isOk()).andExpect(jsonPath("$.role").value("CUSTOMER"));
        adminPut("/api/admin/users/" + second + "/active", "{\"active\":false}").andExpect(status().isConflict());

        // ponovo aktiviran admin se racuna
        adminPut("/api/admin/users/" + inactive + "/active", "{\"active\":true}").andExpect(status().isOk());
        adminPut("/api/admin/users/" + second + "/active", "{\"active\":false}").andExpect(status().isOk());
    }
}
