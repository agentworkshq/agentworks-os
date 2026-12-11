package dev.agentworkshq.os.ai.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;

class DailyOrgQuotaTest {

    private final AtomicReference<Instant> now = new AtomicReference<>(Instant.parse("2026-09-19T10:00:00Z"));
    private final Clock clock = new Clock() {
        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now.get();
        }
    };
    private final DailyOrgQuota quota = new DailyOrgQuota(clock, 2);

    @Test
    void callsBeyondTheLimitAreRefusedForThatOrganizationOnly() {
        assertThat(quota.tryAcquire(1)).isTrue();
        assertThat(quota.tryAcquire(1)).isTrue();
        assertThat(quota.tryAcquire(1)).isFalse();

        assertThat(quota.remaining(1)).isZero();
        assertThat(quota.tryAcquire(2)).isTrue();
        assertThat(quota.remaining(2)).isEqualTo(1);
    }

    @Test
    void aNewUtcDayStartsAtZeroAgain() {
        quota.tryAcquire(1);
        quota.tryAcquire(1);
        assertThat(quota.tryAcquire(1)).isFalse();

        now.set(Instant.parse("2026-09-20T00:00:00Z"));

        assertThat(quota.remaining(1)).isEqualTo(2);
        assertThat(quota.tryAcquire(1)).isTrue();
    }

    @Test
    void theDayEndsAtUtcMidnightWhateverTheLocalZone() {
        now.set(Instant.parse("2026-09-19T23:59:30Z"));

        assertThat(quota.secondsUntilReset()).isEqualTo(30);
    }

    @Test
    void refusedCallsDoNotCount() {
        quota.tryAcquire(1);
        quota.tryAcquire(1);
        quota.tryAcquire(1);
        quota.tryAcquire(1);

        assertThat(quota.remaining(1)).isZero();
    }
}
