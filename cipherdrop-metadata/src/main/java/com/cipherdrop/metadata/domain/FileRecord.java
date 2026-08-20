package com.cipherdrop.metadata.domain;

import com.cipherdrop.shared.model.FileState;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.util.UUID;

/**
 * Persistent record describing one stored (encrypted) file. This row &mdash; not
 * the blob &mdash; is the authoritative state of the file.
 *
 * <p>The {@code envelopeKey} is the server-side key that wraps the blob at rest.
 * Setting it to {@code null} (crypto-shredding) makes the blob permanently
 * unrecoverable. The {@link Version @Version} field provides optimistic locking
 * for general updates; the one-time claim additionally relies on a conditional
 * {@code UPDATE ... WHERE state = 'AVAILABLE'} for atomicity.
 */
@Entity
@Table(name = "files")
public class FileRecord {

    @Id
    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(length = 36)
    private UUID id;

    @Column(name = "storage_path", nullable = false, length = 512)
    private String storagePath;

    /** Base64 AES-256 envelope key; {@code null} once the file is shredded. */
    @Column(name = "envelope_key", length = 128)
    private String envelopeKey;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private FileState state;

    @Column(name = "size_bucket")
    private Long sizeBucket;

    /** Uploader's email, notified when the file is downloaded. Nullable. */
    @Column(name = "notify_email", length = 320)
    private String notifyEmail;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @Version
    private long version;

    public FileRecord() {
        // required by JPA; also used by the service layer when creating records
    }

    public UUID getId() {
        return id;
    }

    public void setId(UUID id) {
        this.id = id;
    }

    public String getStoragePath() {
        return storagePath;
    }

    public void setStoragePath(String storagePath) {
        this.storagePath = storagePath;
    }

    public String getEnvelopeKey() {
        return envelopeKey;
    }

    public void setEnvelopeKey(String envelopeKey) {
        this.envelopeKey = envelopeKey;
    }

    public FileState getState() {
        return state;
    }

    public void setState(FileState state) {
        this.state = state;
    }

    public Long getSizeBucket() {
        return sizeBucket;
    }

    public void setSizeBucket(Long sizeBucket) {
        this.sizeBucket = sizeBucket;
    }

    public String getNotifyEmail() {
        return notifyEmail;
    }

    public void setNotifyEmail(String notifyEmail) {
        this.notifyEmail = notifyEmail;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }

    public Instant getExpiresAt() {
        return expiresAt;
    }

    public void setExpiresAt(Instant expiresAt) {
        this.expiresAt = expiresAt;
    }

    public long getVersion() {
        return version;
    }
}
