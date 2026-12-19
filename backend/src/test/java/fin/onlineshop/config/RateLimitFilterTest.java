package fin.onlineshop.config;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;

// Ogranicenje zahteva po IP adresi, bez Spring-a i baze (brzo). Sat je lazni, da ne cekamo 15 minuta.
class RateLimitFilterTest {

    // sat koji test pomera rucno
    static class TestClock extends Clock {
        Instant now = Instant.parse("2026-12-01T12:00:00Z");
        @Override public ZoneOffset getZone() { return ZoneOffset.UTC; }
        @Override public Clock withZone(java.time.ZoneId zone) { return this; }
        @Override public Instant instant() { return now; }
    }

    private final TestClock clock = new TestClock();
    private final RateLimitFilter filter = new RateLimitFilter(true, clock);

    // vraca status: 200 ako je zahtev pusten dalje (do kontrolera), inace ono sto je filter vratio
    private int send(String method, String path, String ip) throws Exception
    {
        MockHttpServletRequest request = new MockHttpServletRequest(method, path);
        request.setRequestURI(path);
        request.setRemoteAddr(ip);
        MockHttpServletResponse response = new MockHttpServletResponse();
        MockFilterChain chain = new MockFilterChain();
        filter.doFilter(request, response, chain);
        return chain.getRequest() != null ? 200 : response.getStatus();
    }

    // pogadjanje broja porudzbine: 20 pokusaja prolazi, 21. dobija 429
    @Test
    void trackIsLimitedPerIp() throws Exception
    {
        for (int i = 0; i < 20; i++)
        {
            assertThat(send("POST", "/api/orders/track", "10.0.0.1")).isEqualTo(200);
        }
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/orders/track");
        request.setRemoteAddr("10.0.0.1");
        MockHttpServletResponse response = new MockHttpServletResponse();
        filter.doFilter(request, response, new MockFilterChain());

        assertThat(response.getStatus()).isEqualTo(429);
        assertThat(response.getHeader("Retry-After")).isEqualTo("900");
        assertThat(response.getContentAsString()).contains("Previše pokušaja. Pokušajte ponovo za 15 min!");

        // druga adresa nije pogodjena
        assertThat(send("POST", "/api/orders/track", "10.0.0.2")).isEqualTo(200);
    }

    // posle 15 minuta brojac krece iz pocetka
    @Test
    void windowResetsAfter15Minutes() throws Exception
    {
        for (int i = 0; i < 10; i++)
        {
            send("POST", "/api/orders", "10.0.0.3");
        }
        assertThat(send("POST", "/api/orders", "10.0.0.3")).isEqualTo(429);

        clock.now = clock.now.plus(Duration.ofMinutes(14));
        assertThat(send("POST", "/api/orders", "10.0.0.3")).isEqualTo(429);

        clock.now = clock.now.plus(Duration.ofMinutes(1));
        assertThat(send("POST", "/api/orders", "10.0.0.3")).isEqualTo(200);
    }

    // svaka putanja ima svoj brojac i svoje ogranicenje
    @Test
    void eachRuleHasItsOwnLimit() throws Exception
    {
        for (int i = 0; i < 10; i++)
        {
            assertThat(send("POST", "/api/auth/register", "10.0.0.4")).isEqualTo(200);
        }
        assertThat(send("POST", "/api/auth/register", "10.0.0.4")).isEqualTo(429);

        // prijava sa iste adrese ima svoj brojac (20)
        assertThat(send("POST", "/api/auth/login", "10.0.0.4")).isEqualTo(200);

        // placanje: ID porudzbine u putanji ne pravi novi brojac
        for (int i = 0; i < 20; i++)
        {
            assertThat(send("POST", "/api/orders/" + (i + 1) + "/payment", "10.0.0.4")).isEqualTo(200);
        }
        assertThat(send("POST", "/api/orders/99/payment", "10.0.0.4")).isEqualTo(429);
    }

    // zahtev za novu lozinku: 10 (svaki salje link i brise stari), potvrda: 20
    @Test
    void passwordResetIsLimited() throws Exception
    {
        for (int i = 0; i < 10; i++)
        {
            assertThat(send("POST", "/api/auth/password-reset/request", "10.0.0.7")).isEqualTo(200);
        }
        assertThat(send("POST", "/api/auth/password-reset/request", "10.0.0.7")).isEqualTo(429);

        for (int i = 0; i < 20; i++)
        {
            assertThat(send("POST", "/api/auth/password-reset/confirm", "10.0.0.7")).isEqualTo(200);
        }
        assertThat(send("POST", "/api/auth/password-reset/confirm", "10.0.0.7")).isEqualTo(429);
    }

    // GET i ostale putanje se ne ogranicavaju (katalog, korpa, pregled porudzbine)
    @Test
    void otherRequestsAreNotLimited() throws Exception
    {
        for (int i = 0; i < 100; i++)
        {
            assertThat(send("POST", "/api/cart/items", "10.0.0.5")).isEqualTo(200);
            assertThat(send("GET", "/api/orders/5", "10.0.0.5")).isEqualTo(200);
            assertThat(send("GET", "/api/catalog/products", "10.0.0.5")).isEqualTo(200);
        }
    }

    @Test
    void canBeTurnedOff() throws Exception
    {
        RateLimitFilter off = new RateLimitFilter(false, clock);
        for (int i = 0; i < 50; i++)
        {
            MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/orders/track");
            request.setRemoteAddr("10.0.0.6");
            MockFilterChain chain = new MockFilterChain();
            off.doFilter(request, new MockHttpServletResponse(), chain);
            assertThat(chain.getRequest()).isNotNull();
        }
    }
}
