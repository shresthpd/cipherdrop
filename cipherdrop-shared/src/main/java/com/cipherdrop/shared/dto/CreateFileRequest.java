package com.cipherdrop.shared.dto;

/**
 * Request to register a new file. The Transfer Service calls this before it
 * starts streaming, to obtain a file id and a server-side envelope key.
 *
 * @param sizeBucket  optional padded size bucket (bytes) to limit metadata
 *                    leakage; may be {@code null}.
 * @param notifyEmail the uploader's email, to notify when the file is
 *                    downloaded; may be {@code null}.
 */
public record CreateFileRequest(Long sizeBucket, String notifyEmail) {
}
