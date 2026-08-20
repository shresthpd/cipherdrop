package com.cipherdrop.shared.dto;

import java.util.UUID;

/**
 * Result of a successful atomic one-time claim. Returned to the Transfer
 * Service so it can locate and decrypt the blob for the single allowed
 * download. A second claim of the same file fails.
 */
public record ClaimResponse(UUID fileId, String storagePath, String envelopeKey, String notifyEmail) {
}
