package fin.onlineshop.config;

import fin.onlineshop.TestcontainersConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class SwaggerDisabledTest {

    @Autowired
    MockMvc mvc;

    @Test
    void swaggerIsOffOutsideDev() throws Exception
    {
        for (String path : new String[] {"/v3/api-docs", "/v3/api-docs/swagger-config", "/swagger-ui.html", "/swagger-ui/index.html"})
        {
            mvc.perform(get(path)).andExpect(status().isNotFound());
            mvc.perform(get(path).with(user("admin@test.rs").roles("ADMIN"))).andExpect(status().isNotFound());
        }
    }
}
