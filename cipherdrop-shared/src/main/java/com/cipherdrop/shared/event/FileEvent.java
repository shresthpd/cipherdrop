package com.cipherdrop.shared.event;

import java.time.Instant;
import java.util.UUID;

/**
 * A small domain event about a file. Only these lightweight messages travel
 * through RabbitMQ &mdash; never file bytes.
 *
 * @param eventId     unique id for this event, used by consumers to dedupe
 *                    (idempotent processing)
 * @param fileId      the file the event concerns
 * @param storagePath the blob location (for deletion)
 * @param type        one of the routing keys in {@link EventNames}
 * @param occurredAt  when the event was created
 * @param notifyEmail uploader's email for download notifications (nullable)
 */
public record FileEvent(UUID eventId, UUID fileId, String storagePath, String type,
                        Instant occurredAt, String notifyEmail) {
}
