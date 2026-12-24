package fin.onlineshop.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.server.PathContainer;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.util.pattern.PathPattern;
import org.springframework.web.util.pattern.PathPatternParser;

import java.io.IOException;
import java.time.Clock;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Component
@Order(-110)
public class RateLimitFilter extends OncePerRequestFilter {

    static final Duration WINDOW = Duration.ofMinutes(15);
    private static final int MAX_TRACKED = 100_000;

    record Rule(String name, PathPattern pattern, int limit) { }

    private static final PathPatternParser PARSER = new PathPatternParser();
    static final List<Rule> RULES = List.of(
            new Rule("login", PARSER.parse("/api/auth/login"), 20),
            new Rule("login-2fa", PARSER.parse("/api/auth/login/2fa"), 20),
            new Rule("register", PARSER.parse("/api/auth/register"), 10),
            new Rule("checkout", PARSER.parse("/api/orders"), 10),
            new Rule("cancel", PARSER.parse("/api/orders/*/cancel"), 20),
            new Rule("return", PARSER.parse("/api/orders/*/return"), 10),
            new Rule("track", PARSER.parse("/api/orders/track"), 20),
            new Rule("payment", PARSER.parse("/api/orders/*/payment"), 20),
            new Rule("reset-request", PARSER.parse("/api/auth/password-reset/request"), 10),
            new Rule("reset-confirm", PARSER.parse("/api/auth/password-reset/confirm"), 20));

    private record Window(long start, int count, boolean blocked) { }

    private final boolean enabled;
    private final Clock clock;
    private final int maxTracked;
    private final Map<String, Window> windows = new ConcurrentHashMap<>();

    @Autowired
    public RateLimitFilter(@Value("${shop.rate-limit.enabled:true}") boolean enabled)
    {
        this(enabled, Clock.systemUTC(), MAX_TRACKED);
    }

    RateLimitFilter(boolean enabled, Clock clock, int maxTracked)
    {
        this.maxTracked = maxTracked;
        this.enabled = enabled;
        this.clock = clock;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request)
    {
        return !enabled || !"POST".equals(request.getMethod());
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain) throws ServletException, IOException
    {
        PathContainer path = PathContainer.parsePath(request.getRequestURI());
        for (Rule rule : RULES)
        {
            if (rule.pattern().matches(path))
            {
                long retryAfter = hit(rule.name() + "|" + request.getRemoteAddr(), rule.limit());
                if (retryAfter > 0)
                {
                    long minutes = Math.max(1, (retryAfter + 59) / 60);
                    response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
                    response.setHeader("Retry-After", String.valueOf(retryAfter));
                    response.setContentType("application/json;charset=UTF-8");
                    response.getWriter().write("{\"message\":\"Previše pokušaja. Pokušajte ponovo za " + minutes + " min!\"}");
                    return;
                }
                break;
            }
        }
        chain.doFilter(request, response);
    }

    private long hit(String key, int limit)
    {
        long now = clock.millis();
        if (windows.size() >= maxTracked)
        {
            windows.values().removeIf(w -> now - w.start() >= WINDOW.toMillis());
            if (windows.size() >= maxTracked)
            {
                windows.values().removeIf(w -> !w.blocked());
            }
        }

        Window window = windows.compute(key, (k, w) ->
                w == null || now - w.start() >= WINDOW.toMillis() ? new Window(now, 1, false) : new Window(w.start(), w.count() + 1, w.count() >= limit));

        if (window.count() <= limit)
        {
            return 0;
        }
        return Math.max(1, (window.start() + WINDOW.toMillis() - now) / 1000);
    }
}
