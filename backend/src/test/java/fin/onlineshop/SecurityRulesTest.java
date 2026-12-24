package fin.onlineshop;

import fin.onlineshop.catalog.controller.AdminCatalogController;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.mvc.method.RequestMappingInfo;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class SecurityRulesTest {

    private static final Set<String> PUBLIC = Set.of(
            "POST /api/auth/register",
            "POST /api/auth/login",
            "POST /api/auth/login/2fa",
            "GET /api/auth/me",
            "POST /api/auth/password-reset/request",
            "POST /api/auth/password-reset/confirm",
            "GET /api/catalog/categories",
            "GET /api/catalog/attributes",
            "GET /api/catalog/products",
            "GET /api/catalog/products/{id}",
            "GET /api/catalog/images/{name}",
            "GET /api/cart",
            "POST /api/cart/items",
            "PATCH /api/cart/items/{id}",
            "DELETE /api/cart/items/{id}",
            "POST /api/orders",
            "POST /api/orders/track",
            "GET /api/orders/{id}",
            "POST /api/orders/{id}/cancel",
            "POST /api/orders/{id}/payment",
            "POST /api/orders/{id}/return");

    @Autowired
    MockMvc mvc;

    @Autowired
    @Qualifier("requestMappingHandlerMapping")
    RequestMappingHandlerMapping handlerMapping;

    record Endpoint(String method, String path, HandlerMethod handler) {
        @Override
        public String toString() { return method + " " + path; }
    }

    private List<Endpoint> endpoints()
    {
        List<Endpoint> result = new ArrayList<>();
        for (Map.Entry<RequestMappingInfo, HandlerMethod> e : handlerMapping.getHandlerMethods().entrySet())
        {
            HandlerMethod handler = e.getValue();
            if (!handler.getBeanType().getPackageName().startsWith("fin.onlineshop"))
            {
                continue;
            }
            Set<RequestMethod> methods = e.getKey().getMethodsCondition().getMethods();
            for (String path : e.getKey().getPatternValues())
            {
                for (RequestMethod m : methods.isEmpty() ? Set.of(RequestMethod.GET) : methods)
                {
                    result.add(new Endpoint(m.name(), path, handler));
                }
            }
        }
        assertThat(result).as("nijedna putanja nije pronadjena").isNotEmpty();
        return result;
    }

    private int status(Endpoint endpoint, RequestPostProcessor who) throws Exception
    {
        String path = endpoint.path().replaceAll("\\{[^}]+}", "1");
        var builder = request(HttpMethod.valueOf(endpoint.method()), path)
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{}");
        if (who != null)
        {
            builder.with(who);
        }
        return mvc.perform(builder).andReturn().getResponse().getStatus();
    }

    @Test
    void everyNonPublicEndpointRejectsAnonymous() throws Exception
    {
        for (Endpoint endpoint : endpoints())
        {
            if (PUBLIC.contains(endpoint.toString()))
            {
                continue;
            }
            assertThat(status(endpoint, null)).as(endpoint + " bez prijave").isIn(401, 403);
        }
    }

    @Test
    void adminEndpointsRejectCustomerAndModerator() throws Exception
    {
        for (Endpoint endpoint : endpoints())
        {
            if (!endpoint.path().startsWith("/api/admin/"))
            {
                continue;
            }
            assertThat(status(endpoint, user("kupac@test.rs").roles("CUSTOMER"))).as(endpoint + " kao kupac").isEqualTo(403);
            assertThat(status(endpoint, user("moderator@test.rs").roles("MODERATOR"))).as(endpoint + " kao moderator").isEqualTo(403);
        }
    }

    @Test
    void moderatorEndpointsRejectCustomerAndOnlyModeratorChanges() throws Exception
    {
        for (Endpoint endpoint : endpoints())
        {
            if (!endpoint.path().startsWith("/api/moderator/"))
            {
                continue;
            }
            assertThat(status(endpoint, user("kupac@test.rs").roles("CUSTOMER"))).as(endpoint + " kao kupac").isEqualTo(403);
            if (!endpoint.method().equals("GET"))
            {
                assertThat(status(endpoint, user("admin@test.rs").roles("ADMIN"))).as(endpoint + " kao admin").isEqualTo(403);
            }

            Class<?> controller = endpoint.handler().getBeanType();
            assertThat(controller.getSimpleName()).as(endpoint + ": moderator putanja sme samo u Moderator...Controller").startsWith("Moderator");
            assertThat(AnnotatedElementUtils.findMergedAnnotation(controller, PreAuthorize.class)).as(controller.getSimpleName() + " nema @PreAuthorize").isNotNull();
        }
    }

    @Test
    void adminControllersHaveBothLocks()
    {
        for (Endpoint endpoint : endpoints())
        {
            Class<?> controller = endpoint.handler().getBeanType();
            boolean adminController = controller.getSimpleName().startsWith("Admin");
            boolean adminPath = endpoint.path().startsWith("/api/admin/");

            if (adminController || adminPath)
            {
                assertThat(adminPath).as(endpoint + " u " + controller.getSimpleName() + " mora biti ispod /api/admin").isTrue();
                assertThat(adminController).as(endpoint + ": admin putanja sme samo u Admin...Controller").isTrue();

                PreAuthorize rule = AnnotatedElementUtils.findMergedAnnotation(controller, PreAuthorize.class);
                assertThat(rule).as(controller.getSimpleName() + " nema @PreAuthorize").isNotNull();
                assertThat(rule.value()).isEqualTo("hasRole('ADMIN')");
            }
        }
    }

    @Test
    @WithMockUser(roles = "CUSTOMER")
    void preAuthorizeWorksWithoutUrlRule()
    {
        assertThatThrownBy(() -> adminCatalogController.product(3L)).isInstanceOf(AccessDeniedException.class);
    }

    @Autowired
    AdminCatalogController adminCatalogController;

    @Test
    void publicListMatchesRealEndpoints()
    {
        Set<String> real = Set.copyOf(endpoints().stream().map(Endpoint::toString).toList());
        assertThat(real).containsAll(PUBLIC);
    }
}
