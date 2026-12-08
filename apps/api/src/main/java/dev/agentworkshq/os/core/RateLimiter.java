package dev.agentworkshq.os.core;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.LongSupplier;

/**
 * Counts requests per caller in fixed time windows. The counts are kept in memory, so each instance
 * of the application counts for itself and a restart starts over.
 */
public class RateLimiter {

    private record Key(RateLimit limit, String caller) {}

    private record Window(long startedAt, long length, int requests) {}

    private final RateLimitProperties properties;
    private final LongSupplier nanoTime;
    private final long cleanupNanos;
    private final Map<Key, Window> windows = new ConcurrentHashMap<>();
    private final AtomicLong lastCleanup;

    RateLimiter(RateLimitProperties properties, LongSupplier nanoTime) {
        this.properties = properties;
        this.nanoTime = nanoTime;
        this.cleanupNanos = properties.window().toNanos();
        this.lastCleanup = new AtomicLong(nanoTime.getAsLong());
    }

    /** Counts a request and tells whether it is within the limit. */
    public boolean tryAcquire(RateLimit limit, String caller) {
        long now = nanoTime.getAsLong();
        forgetFinishedWindows(now);
        int allowed = properties.limitOf(limit);
        long length = properties.windowOf(limit).toNanos();
        Window window = windows.compute(new Key(limit, caller), (key, current) -> {
            if (current == null || isFinished(current, now)) {
                return new Window(now, length, 1);
            }
            // Stops counting just past the limit, so the number cannot overflow.
            return new Window(current.startedAt(), length, Math.min(current.requests(), allowed) + 1);
        });
        return window.requests() <= allowed;
    }

    int trackedCallers() {
        return windows.size();
    }

    // At most once per window, so that callers who went away do not occupy memory.
    private void forgetFinishedWindows(long now) {
        long previous = lastCleanup.get();
        if (now - previous >= cleanupNanos && lastCleanup.compareAndSet(previous, now)) {
            windows.values().removeIf(window -> isFinished(window, now));
        }
    }

    // Differences are compared, because nanoTime may be negative.
    private boolean isFinished(Window window, long now) {
        return now - window.startedAt() >= window.length();
    }
}
