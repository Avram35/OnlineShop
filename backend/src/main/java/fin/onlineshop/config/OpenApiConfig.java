package fin.onlineshop.config;

import fin.onlineshop.auth.entity.Role;
import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.Operation;
import io.swagger.v3.oas.models.PathItem;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.responses.ApiResponse;
import io.swagger.v3.oas.models.responses.ApiResponses;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.web.access.WebInvocationPrivilegeEvaluator;

import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

@Configuration
@ConditionalOnProperty(name = "springdoc.api-docs.enabled", havingValue = "true")
public class OpenApiConfig {

    private static final String SESSION = "session";

    @Bean
    OpenAPI onlineShopApi()
    {
        return new OpenAPI()
                .components(new Components().addSecuritySchemes(SESSION, new SecurityScheme()
                        .type(SecurityScheme.Type.APIKEY)
                        .in(SecurityScheme.In.COOKIE)
                        .name("JSESSIONID")
                        .description("Kolačić postavlja POST /api/auth/login. Ovde ne treba ništa upisivati.")))
                .info(new Info()
                        .title("OnlineShop API")
                        .version("1.0")
                        .description("""
                                Prijava je preko sesije (kolačić JSESSIONID), ne preko tokena.

                                1. GET /api/auth/me postavlja kolačić XSRF-TOKEN.
                                2. POST /api/auth/login sa emailom i lozinkom.
                                3. Ostali zahtevi idu u istoj sesiji, a CSRF zaglavlje se dodaje samo.

                                Uz svaku putanju piše ko sme da je pozove. Greške su {"message": "...", "fields": {...}}."""));
    }

    @Bean
    OpenApiCustomizer accessByRole(WebInvocationPrivilegeEvaluator access)
    {
        return api -> {
            api.path("/api/auth/logout", new PathItem().post(new Operation()
                    .addTagsItem("auth-controller")
                    .operationId("logout")
                    .responses(new ApiResponses().addApiResponse("204", new ApiResponse().description("No Content")))));
            api.getPaths().forEach((path, item) -> item.readOperationsMap()
                    .forEach((method, operation) -> describe(operation, access, path, method.name())));
        };
    }

    private static void describe(Operation operation, WebInvocationPrivilegeEvaluator access, String path, String method)
    {
        Authentication guest = new AnonymousAuthenticationToken("swagger", "guest", AuthorityUtils.createAuthorityList("ROLE_ANONYMOUS"));
        if (access.isAllowed("", path, method, guest))
        {
            operation.setDescription("Pristup: svi");
            return;
        }
        List<Role> roles = Arrays.stream(Role.values())
                .filter(role -> access.isAllowed("", path, method, UsernamePasswordAuthenticationToken.authenticated(
                        "swagger", null, AuthorityUtils.createAuthorityList("ROLE_" + role.name()))))
                .toList();
        operation.setDescription("Pristup: " + roles.stream().map(Role::name).collect(Collectors.joining(", ")));
        operation.addSecurityItem(new SecurityRequirement().addList(SESSION));
        operation.getResponses().addApiResponse("401", new ApiResponse().description("Niste prijavljeni"));
        operation.getResponses().addApiResponse("403", new ApiResponse().description("Nemate pravo pristupa"));
    }
}
