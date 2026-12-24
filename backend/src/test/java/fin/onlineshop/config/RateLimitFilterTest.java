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

class RateLimitFilterTest {

    static class TestClock extends Clock {
        Instant now = Instant.parse("2026-12-01T12:00:00Z");
        @Override public ZoneOffset getZone() { return ZoneOffset.UTC; }
        @Override public Clock withZone(java.time.ZoneId zone) { return this; }
        @Override public Instant instant() { return now; }
    }

    private final TestClock clock = new TestClock();
    private final RateLimitFilter filter = new RateLimitFilter(true, clock, 100);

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

        assertThat(send("POST", "/api/orders/track", "10.0.0.2")).isEqualTo(200);
    }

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

    @Test
    void eachRuleHasItsOwnLimit() throws Exception
    {
        for (int i = 0; i < 10; i++)
        {
            assertThat(send("POST", "/api/auth/register", "10.0.0.4")).isEqualTo(200);
        }
        assertThat(send("POST", "/api/auth/register", "10.0.0.4")).isEqualTo(429);

        assertThat(send("POST", "/api/auth/login", "10.0.0.4")).isEqualTo(200);

        for (int i = 0; i < 20; i++)
        {
            assertThat(send("POST", "/api/orders/" + (i + 1) + "/payment", "10.0.0.4")).isEqualTo(200);
        }
        assertThat(send("POST", "/api/orders/99/payment", "10.0.0.4")).isEqualTo(429);
    }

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
    void cancelAndReturnAreLimited() throws Exception
    {
        for (int i = 0; i < 20; i++)
        {
            assertThat(send("POST", "/api/orders/" + (i + 1) + "/cancel", "10.0.0.8")).isEqualTo(200);
            assertThat(send("POST", "/api/orders/" + (i + 1) + "/return", "10.0.0.8")).isEqualTo(i < 10 ? 200 : 429);
        }
        assertThat(send("POST", "/api/orders/99/cancel", "10.0.0.8")).isEqualTo(429);
    }

    @Test
    void manyAddressesDoNotUnblockAttacker() throws Exception
    {
        for (int i = 0; i < 21; i++)
        {
            send("POST", "/api/auth/login", "10.0.0.9");
        }
        for (int i = 0; i < 500; i++)
        {
            assertThat(send("POST", "/api/auth/login", "10.1." + i / 250 + "." + i % 250)).isEqualTo(200);
        }
        assertThat(send("POST", "/api/auth/login", "10.0.0.9")).isEqualTo(429);
    }

    @Test
    void canBeTurnedOff() throws Exception
    {
        RateLimitFilter off = new RateLimitFilter(false, clock, 100);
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
