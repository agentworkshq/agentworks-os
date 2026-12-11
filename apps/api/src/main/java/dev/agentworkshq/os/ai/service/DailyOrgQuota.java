package dev.agentworkshq.os.ai.service;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Counts the AI calls of each organization per UTC day. The counts are kept in memory: each instance of the
 * application counts for itself, and a restart starts the day at zero again.
 */
final class DailyOrgQuota {

    private record Day(LocalDate date, int calls) {}

    private final Clock clock;
    private final int limit;
    private final Map<Long, Day> days = new ConcurrentHashMap<>();
    private LocalDate lastCleanup;

    DailyOrgQuota(Clock clock, int limit) {
        this.clock = clock;
        this.limit = limit;
        this.lastCleanup = today();
    }

    /** Counts a call and tells whether the organization is still within today's limit. */
    boolean tryAcquire(long orgId) {
        LocalDate today = today();
        forgetPastDays(today);
        boolean[] allowed = {false};
        days.compute(orgId, (id, current) -> {
            int calls = current == null || !current.date().equals(today) ? 0 : current.calls();
            if (calls >= limit) {
                return new Day(today, calls);
            }
            allowed[0] = true;
            return new Day(today, calls + 1);
        });
        return allowed[0];
    }

    /** The calls left today. */
    int remaining(long orgId) {
        Day day = days.get(orgId);
        int used = day == null || !day.date().equals(today()) ? 0 : day.calls();
        return Math.max(0, limit - used);
    }

    /** The seconds until the next UTC day starts, at least 1. */
    long secondsUntilReset() {
        var now = clock.instant().atZone(ZoneOffset.UTC);
        var midnight = now.toLocalDate().plusDays(1).atStartOfDay(ZoneOffset.UTC);
        return Math.max(1, Duration.between(now, midnight).toSeconds());
    }

    // Once per day, so that organizations that stopped using AI do not occupy memory.
    private synchronized void forgetPastDays(LocalDate today) {
        if (!today.equals(lastCleanup)) {
            lastCleanup = today;
            days.values().removeIf(day -> day.date().isBefore(today));
        }
    }

    private LocalDate today() {
        return LocalDate.now(clock.withZone(ZoneOffset.UTC));
    }
}
