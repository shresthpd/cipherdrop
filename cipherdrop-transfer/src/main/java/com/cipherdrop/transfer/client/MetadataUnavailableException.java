package com.cipherdrop.transfer.client;

/**
 * Raised when the Metadata Service can't be reached (circuit open, timeout,
 * connection error). Maps to HTTP 503 so callers can back off and retry later.
 */
public class MetadataUnavailableException extends RuntimeException {

    public MetadataUnavailableException(String operation, Throwable cause) {
        super("Metadata service unavailable during " + operation, cause);
    }
}
