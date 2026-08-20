package com.cipherdrop.shredder.listener;

import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Remembers which event ids have been fully processed so redelivered messages
 * are not handled twice. A bounded LRU keeps memory flat.
 *
 * <p>In-memory only: it does not dedupe across instances or restarts. A
 * production deployment would back this with Redis. The handlers are idempotent
 * anyway, so this is defence in depth.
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
