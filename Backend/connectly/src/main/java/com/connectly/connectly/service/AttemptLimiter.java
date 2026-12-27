package com.connectly.connectly.service;

import org.springframework.stereotype.Component;
import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.ConcurrentHashMap;

/** In-memory limiter: resets on restart and is per server instance. */
@Component
public class AttemptLimiter {
    private record Window(int count, Instant resetAt) {}
    private final ConcurrentHashMap<String, Window> windows = new ConcurrentHashMap<>();

    public void check(String key, int max) {
        Window w = windows.get(key);
        if (w != null && w.resetAt().isAfter(Instant.now()) && w.count() >= max) {
            throw new IllegalStateException("Too many attempts. Please try again later.");
        }
    }

    public void record(String key, Duration period) {
        Instant now = Instant.now();
        if (windows.size() > 10_000) windows.values().removeIf(w -> w.resetAt().isBefore(now));
        windows.merge(key, new Window(1, now.plus(period)), (old, fresh) ->
                old.resetAt().isBefore(now) ? fresh : new Window(old.count() + 1, old.resetAt()));
    }

    public void clear(String key) { windows.remove(key); }
}
