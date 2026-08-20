package com.cipherdrop.shared.dto;

import com.cipherdrop.shared.model.FileState;

import java.time.Instant;
import java.util.UUID;

/**
 * Non-sensitive status view of a file. Never exposes the envelope key.
 */
public record FileStatusResponse(UUID fileId, FileState state, Instant expiresAt) {
}
