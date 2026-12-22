package fin.onlineshop.auth.service;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;

class LoginThrottleTest {

    static class TestClock extends Clock {
        Instant now = Instant.parse("2026-12-22T12:00:00Z");
        @Override public ZoneId getZone() { return ZoneOffset.UTC; }
        @Override public Clock withZone(ZoneId zone) { return this; }
        @Override public Instant instant() { return now; }
    }

    private final TestClock clock = new TestClock();
    private final LoginThrottle throttle = new LoginThrottle(clock, 10);

    private void fail(String key, int times)
    {
        for (int i = 0; i < times; i++)
        {
            assertThat(throttle.tryAttempt(key)).isZero();
        }
    }

    private void pass(Duration time)
    {
        clock.now = clock.now.plus(time);
    }

    @Test
    void waitGrowsButNeverPastFiveMinutes()
    {
        fail("a", 5);
        assertThat(throttle.tryAttempt("a")).isEqualTo(30);
        pass(Duration.ofSeconds(30));
        fail("a", 1);
        assertThat(throttle.tryAttempt("a")).isEqualTo(60);
        pass(Duration.ofMinutes(1));
        for (int i = 0; i < 10; i++)
        {
            fail("a", 1);
            assertThat(throttle.tryAttempt("a")).isEqualTo(300);
            pass(Duration.ofMinutes(5));
        }
        assertThat(throttle.tryAttempt("a")).isZero();
    }

    @Test
    void rejectedAttemptsDoNotExtendTheWait()
    {
        fail("a", 5);
        for (int i = 0; i < 50; i++)
        {
            assertThat(throttle.tryAttempt("a")).isEqualTo(30);
        }
        pass(Duration.ofSeconds(30));
        assertThat(throttle.tryAttempt("a")).isZero();
    }

    @Test
    void successAndQuietPeriodStartOver()
    {
        fail("a", 4);
        throttle.success("a");
        fail("a", 5);
        assertThat(throttle.tryAttempt("a")).isPositive();
        assertThat(throttle.tryAttempt("b")).isZero();

        pass(LoginThrottle.FORGET_AFTER);
        fail("a", 5);
    }

    @Test
    void parallelAttemptsCannotSlipThrough()
    {
        AtomicInteger allowed = new AtomicInteger();
        IntStream.range(0, 200).parallel().forEach(i -> {
            if (throttle.tryAttempt("a") == 0)
            {
                allowed.incrementAndGet();
            }
        });
        assertThat(allowed.get()).isEqualTo(5);
    }

    @Test
    void manyOtherAccountsDoNotEraseTheWait()
    {
        fail("a", 5);
        for (int i = 0; i < 100; i++)
        {
            throttle.tryAttempt("x" + i);
        }
        assertThat(throttle.tryAttempt("a")).isEqualTo(30);
    }
}
