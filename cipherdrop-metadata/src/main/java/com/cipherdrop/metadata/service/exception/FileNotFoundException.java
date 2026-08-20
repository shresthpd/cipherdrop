package com.cipherdrop.metadata.service.exception;

import java.util.UUID;

/** Thrown when no file record exists for the given id. Maps to HTTP 404. */
public class FileNotFoundException extends RuntimeException {

    public FileNotFoundException(UUID id) {
        super("File not found: " + id);
    }
}
