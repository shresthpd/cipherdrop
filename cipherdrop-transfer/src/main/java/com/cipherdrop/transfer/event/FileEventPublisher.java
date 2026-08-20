package com.cipherdrop.transfer.event;

import com.cipherdrop.shared.event.EventNames;
import com.cipherdrop.shared.event.FileEvent;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.UUID;

/**
 * Emits post-download events: one for notifications, one to reclaim the blob.
 */
@Component
public class FileEventPublisher {

    private final RabbitTemplate rabbitTemplate;

    public FileEventPublisher(RabbitTemplate rabbitTemplate) {
        this.rabbitTemplate = rabbitTemplate;
    }

    public void publishDownloaded(UUID fileId, String storagePath, String notifyEmail) {
        rabbitTemplate.convertAndSend(EventNames.EXCHANGE, EventNames.FILE_DOWNLOADED,
                new FileEvent(UUID.randomUUID(), fileId, storagePath, EventNames.FILE_DOWNLOADED,
                        Instant.now(), notifyEmail));
    }

    public void publishBlobDelete(UUID fileId, String storagePath) {
        rabbitTemplate.convertAndSend(EventNames.EXCHANGE, EventNames.BLOB_DELETE,
                new FileEvent(UUID.randomUUID(), fileId, storagePath, EventNames.BLOB_DELETE,
                        Instant.now(), null));
    }
}
