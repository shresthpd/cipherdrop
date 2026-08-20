package com.cipherdrop.metadata.service;

import com.cipherdrop.metadata.domain.FileRecord;
import com.cipherdrop.metadata.event.FileEventPublisher;
import com.cipherdrop.metadata.repository.FileRepository;
import com.cipherdrop.metadata.service.exception.FileNotClaimableException;
import com.cipherdrop.metadata.service.exception.FileNotFoundException;
import com.cipherdrop.shared.dto.ClaimResponse;
import com.cipherdrop.shared.dto.CreateFileRequest;
import com.cipherdrop.shared.dto.CreateFileResponse;
import com.cipherdrop.shared.dto.FileStatusResponse;
import com.cipherdrop.shared.model.FileState;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

/**
 * Application logic for the file lifecycle. Every mutation is transactional so
 * the state machine can never be observed in a half-applied state.
 */
@Service
public class FileService {

    private final FileRepository repository;
    private final EnvelopeKeyGenerator keyGenerator;
    private final FileEventPublisher eventPublisher;
    private final Duration ttl;

    public FileService(FileRepository repository,
                       EnvelopeKeyGenerator keyGenerator,
                       FileEventPublisher eventPublisher,
                       @Value("${cipherdrop.ttl-hours:24}") long ttlHours) {
        this.repository = repository;
        this.keyGenerator = keyGenerator;
        this.eventPublisher = eventPublisher;
        this.ttl = Duration.ofHours(ttlHours);
    }

    /** Registers a new file in {@code AVAILABLE} state with a fresh envelope key. */
    @Transactional
    public CreateFileResponse create(CreateFileRequest request) {
        Instant now = Instant.now();
        UUID id = UUID.randomUUID();
        String envelopeKey = keyGenerator.generateBase64Key();

        FileRecord record = new FileRecord();
        record.setId(id);
        record.setStoragePath("blobs/" + id);
        record.setEnvelopeKey(envelopeKey);
        record.setState(FileState.AVAILABLE);
        record.setSizeBucket(request == null ? null : request.sizeBucket());
        record.setNotifyEmail(request == null ? null : request.notifyEmail());
        record.setCreatedAt(now);
        record.setExpiresAt(now.plus(ttl));
        repository.save(record);

        // Schedule the 24h self-destruct via the delayed-message queue.
        eventPublisher.scheduleExpiry(id, record.getStoragePath());
        return new CreateFileResponse(id, record.getStoragePath(), envelopeKey, record.getExpiresAt());
    }

    /**
     * Attempts the atomic one-time claim. On success the caller receives the
     * storage path and envelope key needed to stream and decrypt the single
     * allowed download.
     *
     * @throws FileNotFoundException     if the file never existed
     * @throws FileNotClaimableException if it was already taken or has expired
     */
    @Transactional
    public ClaimResponse claim(UUID id) {
        int updated = repository.claim(id, Instant.now());
        if (updated == 0) {
            // The claim failed; inspect the row to report an accurate reason.
            FileRecord record = repository.findById(id)
                    .orElseThrow(() -> new FileNotFoundException(id));
            boolean expired = record.getState() == FileState.AVAILABLE
                    && !record.getExpiresAt().isAfter(Instant.now());
            throw new FileNotClaimableException(id, record.getState(), expired);
        }

        FileRecord record = repository.findById(id)
                .orElseThrow(() -> new FileNotFoundException(id));
        return new ClaimResponse(id, record.getStoragePath(), record.getEnvelopeKey(),
                record.getNotifyEmail());
    }

    /** Crypto-shreds the file (idempotent). */
    @Transactional
    public void shred(UUID id) {
        int updated = repository.shred(id);
        if (updated == 0 && !repository.existsById(id)) {
            throw new FileNotFoundException(id);
        }
        // TODO(phase-5): publish EventNames.FILE_SHREDDED.
    }

    @Transactional(readOnly = true)
    public FileStatusResponse getStatus(UUID id) {
        FileRecord record = repository.findById(id)
                .orElseThrow(() -> new FileNotFoundException(id));
        return new FileStatusResponse(id, record.getState(), record.getExpiresAt());
    }
}
