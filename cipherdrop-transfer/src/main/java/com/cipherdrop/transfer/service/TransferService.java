package com.cipherdrop.transfer.service;

import com.cipherdrop.shared.dto.ClaimResponse;
import com.cipherdrop.shared.dto.CreateFileResponse;
import com.cipherdrop.transfer.client.MetadataClient;
import com.cipherdrop.transfer.crypto.EnvelopeCipher;
import com.cipherdrop.transfer.event.FileEventPublisher;
import com.cipherdrop.transfer.storage.BlobStore;
import com.cipherdrop.transfer.web.dto.UploadResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.io.InputStream;
import java.io.OutputStream;
import java.util.UUID;

/**
 * Orchestrates streaming transfers. State lives in the Metadata Service; this
 * service only moves and encrypts bytes.
 */
@Service
public class TransferService {

    private static final Logger log = LoggerFactory.getLogger(TransferService.class);

    private final MetadataClient metadataClient;
    private final BlobStore blobStore;
    private final EnvelopeCipher envelopeCipher;
    private final FileEventPublisher eventPublisher;

    public TransferService(MetadataClient metadataClient,
                           BlobStore blobStore,
                           EnvelopeCipher envelopeCipher,
                           FileEventPublisher eventPublisher) {
        this.metadataClient = metadataClient;
        this.blobStore = blobStore;
        this.envelopeCipher = envelopeCipher;
        this.eventPublisher = eventPublisher;
    }

    /**
     * Registers a file, then streams the body through envelope encryption into
     * object storage. Never buffers the whole file.
     */
    public UploadResponse upload(InputStream body, Long sizeBucket, String notifyEmail) throws Exception {
        CreateFileResponse created = metadataClient.create(sizeBucket, notifyEmail);
        try (InputStream encrypting = envelopeCipher.encryptingStream(body, created.envelopeKey())) {
            blobStore.put(created.storagePath(), encrypting);
        }
        log.info("Stored blob for file {}", created.fileId());
        return new UploadResponse(created.fileId(), created.expiresAt(),
                "/api/v1/download/" + created.fileId());
    }

    /**
     * Atomic one-time claim. Done before any response bytes are written so a
     * rejection (already downloaded / expired) can be relayed cleanly.
     */
    public ClaimResponse claim(UUID fileId) {
        return metadataClient.claim(fileId);
    }

    /**
     * Streams the (decrypted) blob to {@code out}, then destroys the file:
     * crypto-shred the key and delete the blob.
     */
    public void streamAndDestroy(ClaimResponse claim, OutputStream out) throws Exception {
        try (InputStream stored = blobStore.get(claim.storagePath());
             InputStream plaintext = envelopeCipher.decryptingStream(stored, claim.envelopeKey())) {
            plaintext.transferTo(out);
            out.flush();
        }
        // The download succeeded -> the file must die.
        // Key shred stays synchronous and authoritative: once it returns, the
        // data is unrecoverable regardless of what happens to the blob.
        metadataClient.shred(claim.fileId());
        // Blob deletion (space reclamation) and notification are async: emitted
        // as events so a slow/failed delete never touches download latency. The
        // Shredder consumes blob.delete with retry; the sweeper is the backstop.
        eventPublisher.publishDownloaded(claim.fileId(), claim.storagePath(), claim.notifyEmail());
        eventPublisher.publishBlobDelete(claim.fileId(), claim.storagePath());
        log.info("Downloaded and shredded file {}", claim.fileId());
    }
}
