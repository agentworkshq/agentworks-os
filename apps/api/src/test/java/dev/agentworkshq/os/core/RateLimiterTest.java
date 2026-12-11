package dev.agentworkshq.os.core;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.Test;

class RateLimiterTest {

    private static final long MINUTE = Duration.ofMinutes(1).toNanos();

    // Starts below zero, as the system clock may.
    private final AtomicLong time = new AtomicLong(-MINUTE / 2);
    private final RateLimiter limiter =
            new RateLimiter(new RateLimitProperties(Duration.ofMinutes(1), 2, 1, 1, 1, 1, Duration.ofHours(1), 1,
            Duration.ofHours(1), 1, 1), time::get);

    @Test
    void aNewWindowAllowsRequestsAgain() {
        assertThat(limiter.tryAcquire(RateLimit.INVITE_CREATE, "a")).isTrue();
        assertThat(limiter.tryAcquire(RateLimit.INVITE_CREATE, "a")).isTrue();
        assertThat(limiter.tryAcquire(RateLimit.INVITE_CREATE, "a")).isFalse();

        time.addAndGet(MINUTE - 1);
        assertThat(limiter.tryAcquire(RateLimit.INVITE_CREATE, "a")).isFalse();

        time.addAndGet(1);
        assertThat(limiter.tryAcquire(RateLimit.INVITE_CREATE, "a")).isTrue();
    }

    @Test
    void callersAndOperationsAreCountedSeparately() {
        assertThat(limiter.tryAcquire(RateLimit.INVITE_ACCEPT, "a")).isTrue();
        assertThat(limiter.tryAcquire(RateLimit.INVITE_ACCEPT, "a")).isFalse();

        assertThat(limiter.tryAcquire(RateLimit.INVITE_ACCEPT, "b")).isTrue();
        assertThat(limiter.tryAcquire(RateLimit.INVITE_CREATE, "a")).isTrue();
    }

    @Test
    void finishedWindowsAreForgotten() {
        limiter.tryAcquire(RateLimit.INVITE_ACCEPT, "a");
        limiter.tryAcquire(RateLimit.INVITE_ACCEPT, "b");

        time.addAndGet(MINUTE);
        limiter.tryAcquire(RateLimit.INVITE_ACCEPT, "c");

        assertThat(limiter.trackedCallers()).isOne();
    }
}
