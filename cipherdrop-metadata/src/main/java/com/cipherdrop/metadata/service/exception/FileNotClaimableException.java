package com.cipherdrop.metadata.service.exception;

import com.cipherdrop.shared.model.FileState;

import java.util.UUID;

/**
 * Thrown when a file exists but cannot be claimed &mdash; it was already
 * downloaded, destroyed, or has expired. Maps to HTTP 409.
 */
public class FileNotClaimableException extends RuntimeException {

    private final transient FileState state;

    public FileNotClaimableException(UUID id, FileState state, boolean expired) {
        super("File " + id + " is not claimable (state=" + state
                + (expired ? ", expired" : "") + ")");
        this.state = state;
    }

    public FileState getState() {
        return state;
    }
}
