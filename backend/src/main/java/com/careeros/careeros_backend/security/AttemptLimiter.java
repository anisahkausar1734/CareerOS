package com.careeros.careeros_backend.security;

import java.time.Duration;
import java.util.HashMap;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

/** Process-local limit for auth endpoints; deploy-wide limits are a later requirement. */
@Component
public class AttemptLimiter {
    private record Window(long start, int count) {}
    private final Map<String, Window> windows = new HashMap<>();
    private static final long WINDOW = Duration.ofMinutes(10).toMillis();
    public synchronized void check(String email, String remoteAddress) {
        long now = System.currentTimeMillis();
        windows.entrySet().removeIf(e -> now - e.getValue().start() >= WINDOW);
        if (windows.size() >= 20000) throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS, "Try again later");
        take("remote:" + remoteAddress, 30, now);
        take("account:" + AccountAccess.normalize(email), 8, now);
    }
    private void take(String key, int max, long now) {
        Window w = windows.getOrDefault(key, new Window(now, 0));
        if (w.count() >= max) throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS, "Too many attempts; try again later");
        windows.put(key, new Window(w.start(), w.count()+1));
    }
}
