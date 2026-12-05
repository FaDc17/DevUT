package com.devut.service;

import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import org.springframework.stereotype.Component;

/** Per-instance protection; use a shared gateway limit when deploying multiple replicas. */
@Component
public class RegistrationRateLimiter {
    private record Window(Instant started, int requests) { }
    private final Map<String, Window> windows = new HashMap<>();

    public synchronized boolean allow(String address) {
        Instant now = Instant.now();
        windows.entrySet().removeIf(e -> !now.isBefore(e.getValue().started.plusSeconds(3600)));
        Window w = windows.get(address);
        if (w == null && windows.size() >= 10000) return false;
        if (w != null && w.requests >= 10) return false;
        windows.put(address, new Window(w == null ? now : w.started, w == null ? 1 : w.requests + 1));
        return true;
    }
}
