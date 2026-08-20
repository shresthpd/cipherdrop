package com.cipherdrop.shared.dto;

import java.time.Instant;
import java.util.UUID;

/**
 * Response after a file record is created.
 *
 * @param fileId      the new file id
 * @param storagePath where the Transfer Service should write the blob
 * @param envelopeKey base64 server-side envelope key used to encrypt the blob
 *                    at rest (deleting it is how the file is crypto-shredded)
 * @param expiresAt   hard 24h expiry instant
 */
public record CreateFileResponse(UUID fileId, String storagePath, String envelopeKey, Instant expiresAt) {
}
