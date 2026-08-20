package com.cipherdrop.shredder.sweeper;

import com.cipherdrop.shared.dto.FileStatusResponse;
import com.cipherdrop.shared.model.FileState;
import com.cipherdrop.shredder.client.MetadataClient;
import com.cipherdrop.shredder.storage.BlobStore;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.Optional;
import java.util.UUID;

/**
 * The backstop. Periodically lists stored blobs and deletes any whose file is
 * gone or already destroyed/expired &mdash; catching orphans left by crashes or
 * dropped messages. Not the primary cleanup path (events are), just the
 * guarantee that storage never leaks over time.
 */
@Component
public class ReconciliationSweeper {

    private static final Logger log = LoggerFactory.getLogger(ReconciliationSweeper.class);
    private static final String PREFIX = "blobs/";

    private final BlobStore blobStore;
    private final MetadataClient metadataClient;

    public ReconciliationSweeper(BlobStore blobStore, MetadataClient metadataClient) {
        this.blobStore = blobStore;
        this.metadataClient = metadataClient;
    }

    @Scheduled(
            initialDelayString = "${cipherdrop.sweeper.initial-delay-ms:3600000}",
            fixedDelayString = "${cipherdrop.sweeper.interval-ms:3600000}")
    public void sweep() {
        try {
            int removed = 0;
            for (String path : blobStore.listBlobPaths()) {
                UUID fileId = parseFileId(path);
                if (fileId == null) {
                    continue;
                }
                Optional<FileStatusResponse> status = metadataClient.status(fileId);
                boolean orphan = status.isEmpty()
                        || status.get().state() == FileState.DESTROYED
                        || status.get().state() == FileState.EXPIRED;
                if (orphan) {
                    blobStore.delete(path);
                    removed++;
                    log.info("Swept orphan blob {}", path);
                }
            }
            if (removed > 0) {
                log.info("Reconciliation sweep removed {} orphan blob(s)", removed);
            }
        } catch (Exception e) {
            log.warn("Reconciliation sweep failed: {}", e.getMessage());
        }
    }

    private UUID parseFileId(String path) {
        if (!path.startsWith(PREFIX)) {
            return null;
        }
        try {
            return UUID.fromString(path.substring(PREFIX.length()));
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
