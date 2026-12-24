package fin.onlineshop.config;

import com.jayway.jsonpath.JsonPath;
import fin.onlineshop.TestcontainersConfiguration;
import fin.onlineshop.auth.entity.Role;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.mvc.method.RequestMappingInfo;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@ActiveProfiles("dev")
class SwaggerDevTest {

    @Autowired
    MockMvc mvc;

    @Autowired
    @Qualifier("requestMappingHandlerMapping")
    RequestMappingHandlerMapping handlerMapping;

    @Test
    void swaggerUiOpensWithoutLogin() throws Exception
    {
        mvc.perform(get("/swagger-ui.html")).andExpect(status().is3xxRedirection());
        mvc.perform(get("/swagger-ui/index.html")).andExpect(status().isOk()).andExpect(header().doesNotExist("Content-Security-Policy"));
    }

    @Test
    void apiDocsListEveryEndpoint() throws Exception
    {
        String json = mvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat((String) JsonPath.read(json, "$.info.title")).isEqualTo("OnlineShop API");
        Map<String, Map<String, Object>> documented = JsonPath.read(json, "$.paths");

        List<String> missing = new ArrayList<>();
        int count = 0;
        for (Map.Entry<RequestMappingInfo, HandlerMethod> e : handlerMapping.getHandlerMethods().entrySet())
        {
            if (!e.getValue().getBeanType().getPackageName().startsWith("fin.onlineshop"))
            {
                continue;
            }
            Set<RequestMethod> methods = e.getKey().getMethodsCondition().getMethods();
            for (String path : e.getKey().getPatternValues())
            {
                for (RequestMethod method : methods.isEmpty() ? Set.of(RequestMethod.GET) : methods)
                {
                    count++;
                    Map<String, Object> operations = documented.get(path);
                    if (operations == null || !operations.containsKey(method.name().toLowerCase()))
                    {
                        missing.add(method + " " + path);
                    }
                }
            }
        }
        assertThat(count).as("broj nasih putanja").isGreaterThan(40);
        assertThat(missing).as("putanje kojih nema u Swagger-u").isEmpty();
        assertThat(documented).containsKey("/api/auth/logout");
    }

    @Test
    void documentedRolesMatchRealAccess() throws Exception
    {
        String json = mvc.perform(get("/v3/api-docs")).andReturn().getResponse().getContentAsString();
        Map<String, Map<String, Map<String, Object>>> documented = JsonPath.read(json, "$.paths");

        for (var path : documented.entrySet())
        {
            for (var operation : path.getValue().entrySet())
            {
                String endpoint = operation.getKey().toUpperCase() + " " + path.getKey();
                String description = (String) operation.getValue().get("description");
                assertThat(description).as(endpoint).startsWith("Pristup: ");
                if (description.equals("Pristup: svi"))
                {
                    assertThat(operation.getValue()).as(endpoint).doesNotContainKey("security");
                    continue;
                }
                assertThat(operation.getValue()).as(endpoint).containsKey("security");
                assertThat(statusFor(path.getKey(), operation.getKey(), null)).as(endpoint + " bez prijave").isEqualTo(401);
                List<String> roles = List.of(description.substring("Pristup: ".length()).split(", "));
                for (Role role : Role.values())
                {
                    boolean denied = statusFor(path.getKey(), operation.getKey(), role) == 403;
                    assertThat(denied).as(endpoint + " kao " + role).isEqualTo(!roles.contains(role.name()));
                }
            }
        }
        assertThat(documented.get("/api/admin/users").get("get").get("description")).isEqualTo("Pristup: ADMIN");
        assertThat(documented.get("/api/moderator/orders").get("get").get("description")).isEqualTo("Pristup: MODERATOR, ADMIN");
        assertThat(documented.get("/api/orders").get("get").get("description")).isEqualTo("Pristup: CUSTOMER, MODERATOR, ADMIN");
        assertThat(documented.get("/api/catalog/products").get("get").get("description")).isEqualTo("Pristup: svi");
    }

    private int statusFor(String path, String method, Role role) throws Exception
    {
        var builder = request(HttpMethod.valueOf(method.toUpperCase()), path.replaceAll("\\{[^}]+}", "1"))
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{}");
        if (role != null)
        {
            builder.with(user("swagger@test.rs").roles(role.name()));
        }
        return mvc.perform(builder).andReturn().getResponse().getStatus();
    }
}
