package com.cipherdrop.shredder.listener;

import com.cipherdrop.shared.event.EventNames;
import com.cipherdrop.shared.event.FileEvent;
import com.cipherdrop.shredder.client.MetadataClient;
import com.cipherdrop.shredder.storage.BlobStore;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

/**
 * Consumes destruction events.
 *
 * <ul>
 *   <li>{@code file.expire} (24h TTL fired): crypto-shred the key, then delete
 *       the blob. Both are idempotent, so a file already downloaded earlier is
 *       handled cleanly.</li>
 *   <li>{@code blob.delete} (after a download): delete the blob only; the key
 *       was already shredded synchronously by Transfer.</li>
 * </ul>
 *
 * Exceptions propagate so the listener's retry policy applies; after exhausting
 * retries the message is dropped and the reconciliation sweep is the backstop.
 */
@Component
public class ShredderListener {

    private static final Logger log = LoggerFactory.getLogger(ShredderListener.class);

    private final MetadataClient metadataClient;
    private final BlobStore blobStore;
    private final IdempotencyGuard idempotencyGuard;

    public ShredderListener(MetadataClient metadataClient, BlobStore blobStore,
                            IdempotencyGuard idempotencyGuard) {
        this.metadataClient = metadataClient;
        this.blobStore = blobStore;
        this.idempotencyGuard = idempotencyGuard;
    }

    @RabbitListener(queues = EventNames.SHREDDER_QUEUE)
    public void onEvent(FileEvent event) throws Exception {
        // Dedupe: skip if we already fully processed this event id. Checked
        // before work and committed only after, so a failed attempt still retries.
        if (idempotencyGuard.alreadyProcessed(event.eventId())) {
            log.info("Skipping duplicate event {} ({})", event.eventId(), event.type());
            return;
        }
        log.info("Received {} for file {}", event.type(), event.fileId());
        if (EventNames.FILE_EXPIRE.equals(event.type())) {
            metadataClient.shred(event.fileId());
            blobStore.delete(event.storagePath());
            log.info("Expired and destroyed file {}", event.fileId());
        } else if (EventNames.BLOB_DELETE.equals(event.type())) {
            blobStore.delete(event.storagePath());
            log.info("Deleted blob for file {}", event.fileId());
        } else {
            log.warn("Ignoring unhandled event type {}", event.type());
        }
        idempotencyGuard.markProcessed(event.eventId());
    }
}
