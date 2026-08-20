package com.cipherdrop.transfer.web.dto;

import java.time.Instant;
import java.util.UUID;

/**
 * Returned after a successful upload. The client combines {@code downloadPath}
 * with its own E2E key (kept client-side) to build the shareable link.
 */
public record UploadResponse(UUID fileId, Instant expiresAt, String downloadPath) {
}
