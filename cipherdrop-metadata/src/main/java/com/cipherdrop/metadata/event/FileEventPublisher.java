package com.cipherdrop.metadata.event;

import com.cipherdrop.shared.event.EventNames;
import com.cipherdrop.shared.event.FileEvent;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.UUID;

/**
 * Publishes the delayed self-destruct schedule when a file is created.
 *
 * <p>The message carries a per-message TTL; after it elapses the delay queue
 * dead-letters it to the Shredder. TTL should match the file's 24h lifetime
 * ({@code cipherdrop.ttl-millis}); it is separately configurable so it can be
 * shortened in tests.
 */
@Component
public class FileEventPublisher {

    private final RabbitTemplate rabbitTemplate;
    private final long ttlMillis;

    public FileEventPublisher(RabbitTemplate rabbitTemplate,
                              @Value("${cipherdrop.ttl-millis}") long ttlMillis) {
        this.rabbitTemplate = rabbitTemplate;
        this.ttlMillis = ttlMillis;
    }

    public void scheduleExpiry(UUID fileId, String storagePath) {
        FileEvent event = new FileEvent(UUID.randomUUID(), fileId, storagePath,
                EventNames.FILE_EXPIRE, Instant.now(), null);
        // TODO: for guaranteed delivery, write to a transactional outbox and relay
        // asynchronously instead of publishing inside the create transaction.
        rabbitTemplate.convertAndSend(EventNames.DELAY_EXCHANGE, EventNames.FILE_EXPIRE, event, message -> {
            message.getMessageProperties().setExpiration(Long.toString(ttlMillis));
            return message;
        });
    }
}
