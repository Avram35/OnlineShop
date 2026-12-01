package fin.onlineshop.config;

import fin.onlineshop.auth.repository.UserAccountRepository;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.logout.HttpStatusReturningLogoutSuccessHandler;
import org.springframework.security.web.authentication.www.BasicAuthenticationFilter;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfException;
import org.springframework.security.web.csrf.CsrfTokenRequestAttributeHandler;

import java.io.IOException;

@Configuration
@EnableMethodSecurity// za @PreAuthorize u kasnijim granama
public class SecurityConfig {

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http, SecurityContextRepository contextRepository, UserAccountRepository users) throws Exception {
        http
                // Sesija u kolacicu (JSESSIONID, HttpOnly). Prijavu radi AuthController.
                .securityContext(context -> context.securityContextRepository(contextRepository))
                // sesija prestaje da vazi kad se lozinka promeni ili nalog deaktivira
                .addFilterAfter(new SessionCheckFilter(users), BasicAuthenticationFilter.class)

                // CSRF za React: token u kolacicu XSRF-TOKEN (citljiv iz JS-a), nazad stize u X-XSRF-TOKEN
                .csrf(csrf -> csrf
                        .csrfTokenRepository(CookieCsrfTokenRepository.withHttpOnlyFalse())
                        .csrfTokenRequestHandler(new CsrfTokenRequestAttributeHandler()))
                .addFilterAfter(new CsrfCookieFilter(), BasicAuthenticationFilter.class)

                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/error").permitAll()
                        .requestMatchers("/api/auth/**").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/catalog/**").permitAll()
                        .requestMatchers("/api/cart/**").permitAll()    // korpa gosta
                        // porudzbina gosta: kupovina, pracenje, pregled i otkazivanje; vlasnistvo proverava OrderService
                        .requestMatchers(HttpMethod.POST, "/api/orders", "/api/orders/track", "/api/orders/*/cancel", "/api/orders/*/payment", "/api/orders/*/return").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/orders/*").permitAll()
                        .requestMatchers("/api/admin/**").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.GET, "/api/moderator/**").hasAnyRole("MODERATOR", "ADMIN")   // admin sme da gleda
                        .requestMatchers("/api/moderator/**").hasRole("MODERATOR")                            // a menja samo moderator
                        .anyRequest().authenticated())

                // JSON umesto preusmeravanja na stranicu za prijavu ili prozora za lozinku
                .exceptionHandling(errors -> errors
                        .authenticationEntryPoint((request, response, e) -> writeError(response, HttpStatus.UNAUTHORIZED, "Niste prijavljeni!"))
                        .accessDeniedHandler((request, response, e) -> writeError(response, HttpStatus.FORBIDDEN, e instanceof CsrfException
                                        ? "Sesija je istekla. Osvežite stranicu i pokušajte ponovo!"
                                        : "Nemate pravo pristupa!")))

                .logout(logout -> logout
                        .logoutUrl("/api/auth/logout")                  // samo POST, uz CSRF token
                        .logoutSuccessHandler(new HttpStatusReturningLogoutSuccessHandler(HttpStatus.NO_CONTENT))
                        .deleteCookies("JSESSIONID"));

        return http.build();
    }

    @Bean
    PasswordEncoder passwordEncoder() 
    {
        return new BCryptPasswordEncoder();
    }

    @Bean
    AuthenticationManager authenticationManager(UserDetailsService userDetailsService, PasswordEncoder passwordEncoder) 
    {
        DaoAuthenticationProvider provider = new DaoAuthenticationProvider(userDetailsService);
        provider.setPasswordEncoder(passwordEncoder);
        return new ProviderManager(provider);
    }

    // AuthController posle prijave ovde upisuje ko je prijavljen; sledeci zahtevi ga citaju iz sesije
    @Bean
    SecurityContextRepository securityContextRepository() 
    {
        return new HttpSessionSecurityContextRepository();
    }

    private static void writeError(HttpServletResponse response, HttpStatus status, String message) throws IOException {
        response.setStatus(status.value());
        response.setContentType("application/json;charset=UTF-8");
        response.getWriter().write("{\"message\":\"" + message + "\"}");
    }
}
