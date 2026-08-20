package com.cipherdrop.shredder.client;

import com.cipherdrop.shared.dto.FileStatusResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;

import java.util.Optional;
import java.util.UUID;

/**
 * Calls into the Metadata Service. Shred is idempotent from the Shredder's point
 * of view: a file that is already gone is treated as success.
 */
@Component
public class MetadataClient {

    private final RestClient restClient;

    public MetadataClient(RestClient metadataRestClient) {
        this.restClient = metadataRestClient;
    }

    /** Crypto-shreds the file. A 404 (already gone) is not an error here. */
    public void shred(UUID fileId) {
        try {
            restClient.post()
                    .uri("/api/v1/files/{id}/shred", fileId)
                    .retrieve()
                    .toBodilessEntity();
        } catch (HttpClientErrorException.NotFound ignored) {
            // already removed
        }
    }

    /** Returns the file's status, or empty if it no longer exists. */
    public Optional<FileStatusResponse> status(UUID fileId) {
        try {
            return Optional.ofNullable(restClient.get()
                    .uri("/api/v1/files/{id}", fileId)
                    .retrieve()
                    .body(FileStatusResponse.class));
        } catch (HttpClientErrorException.NotFound e) {
            return Optional.empty();
        }
    }
}
