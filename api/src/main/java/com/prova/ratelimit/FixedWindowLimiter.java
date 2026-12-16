package com.prova.ratelimit;

import java.time.Clock;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * In-memory fixed one-minute windows per key. Good enough for a single API instance; several instances
 * would each count separately (see DECISIONS.md).
 */
public class FixedWindowLimiter {

    private static final long WINDOW_MS = 60_000;
    private static final int MAX_KEYS = 50_000;

    private record Window(long start, int count) {
    }

    private final Map<String, Window> windows = new ConcurrentHashMap<>();
    private final Clock clock;

    public FixedWindowLimiter(Clock clock) {
        this.clock = clock;
    }

    /** Counts one request; false when the key has used up its budget for the current minute. */
    public boolean tryAcquire(String key, int limit) {
        long now = clock.millis();
        long start = now - now % WINDOW_MS;
        if (windows.size() > MAX_KEYS) {
            windows.values().removeIf(w -> w.start() < start);
        }
        Window w = windows.merge(key, new Window(start, 1),
                (old, fresh) -> old.start() == start ? new Window(start, old.count() + 1) : fresh);
        return w.count() <= limit;
    }

    /** Seconds until the current window ends, for the Retry-After header. */
    public long secondsToReset() {
        long now = clock.millis();
        return (WINDOW_MS - now % WINDOW_MS + 999) / 1000;
    }
}
