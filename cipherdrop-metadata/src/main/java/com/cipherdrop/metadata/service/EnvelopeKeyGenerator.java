package com.cipherdrop.metadata.service;

import org.springframework.stereotype.Component;

import java.security.SecureRandom;
import java.util.Base64;

/**
 * Generates per-file server-side envelope keys (AES-256). The key wraps the blob
 * at rest; deleting it crypto-shreds the file.
 */
@Component
public class EnvelopeKeyGenerator {

    private static final int KEY_BYTES = 32; // AES-256

    private final SecureRandom random = new SecureRandom();

    public String generateBase64Key() {
        byte[] key = new byte[KEY_BYTES];
        random.nextBytes(key);
        return Base64.getEncoder().encodeToString(key);
    }
}
