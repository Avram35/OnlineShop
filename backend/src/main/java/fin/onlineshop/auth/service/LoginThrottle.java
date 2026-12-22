package fin.onlineshop.auth.service;

import fin.onlineshop.common.ApiException;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class LoginThrottle {

    static final Duration FORGET_AFTER = Duration.ofMinutes(15);
    static final int FREE_ATTEMPTS = 4;
    private static final int MAX_TRACKED = 100_000;

    private record Attempts(int count, long last, long blockedUntil) { }

    private final Clock clock;
    private final int maxTracked;
    private final Map<String, Attempts> attempts = new ConcurrentHashMap<>();

    @Autowired
    public LoginThrottle()
    {
        this(Clock.systemUTC(), MAX_TRACKED);
    }

    LoginThrottle(Clock clock, int maxTracked)
    {
        this.clock = clock;
        this.maxTracked = maxTracked;
    }

    public void check(String key, HttpServletResponse response)
    {
        long wait = tryAttempt(key);
        if (wait > 0)
        {
            response.setHeader(HttpHeaders.RETRY_AFTER, String.valueOf(wait));
            String time = wait < 60 ? wait + " s" : (wait + 59) / 60 + " min";
            throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "Previše pokušaja. Pokušajte ponovo za " + time + "!");
        }
    }

    public long tryAttempt(String key)
    {
        long now = clock.millis();
        makeRoom(now);
        long[] waitMillis = {0};
        attempts.compute(key, (k, a) -> {
            if (a != null && a.blockedUntil() > now)
            {
                waitMillis[0] = a.blockedUntil() - now;
                return a;
            }
            int count = a == null || expired(a, now) ? 1 : a.count() + 1;
            return new Attempts(count, now, now + delayAfter(count).toMillis());
        });
        return (waitMillis[0] + 999) / 1000;
    }

    public void success(String key)
    {
        attempts.remove(key);
    }

    static Duration delayAfter(int count)
    {
        if (count <= FREE_ATTEMPTS)
        {
            return Duration.ZERO;
        }
        return switch (count)
        {
            case 5 -> Duration.ofSeconds(30);
            case 6 -> Duration.ofMinutes(1);
            default -> Duration.ofMinutes(5);
        };
    }

    private static boolean expired(Attempts a, long now)
    {
        return now - a.last() >= FORGET_AFTER.toMillis();
    }

    private void makeRoom(long now)
    {
        if (attempts.size() < maxTracked)
        {
            return;
        }
        attempts.values().removeIf(a -> expired(a, now));
        if (attempts.size() >= maxTracked)
        {
            attempts.values().removeIf(a -> a.count() <= FREE_ATTEMPTS);
        }
    }
}
