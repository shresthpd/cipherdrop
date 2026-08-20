package com.cipherdrop.notification.listener;

import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Bounded in-memory dedupe of processed event ids, so a redelivered event does
 * not send a second email. Production would back this with Redis to dedupe
 * across instances.
 */
@Component
public class IdempotencyGuard {

    private static final int MAX_ENTRIES = 10_000;

    private final Map<UUID, Boolean> processed = new LinkedHashMap<>(16, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<UUID, Boolean> eldest) {
            return size() > MAX_ENTRIES;
        }
    };

    public synchronized boolean alreadyProcessed(UUID eventId) {
        return processed.containsKey(eventId);
    }

    public synchronized void markProcessed(UUID eventId) {
        processed.put(eventId, Boolean.TRUE);
    }
}
