package com.cipherdrop.transfer.client;

import com.cipherdrop.shared.dto.ClaimResponse;
import com.cipherdrop.shared.dto.CreateFileRequest;
import com.cipherdrop.shared.dto.CreateFileResponse;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.github.resilience4j.retry.annotation.Retry;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;

import java.util.UUID;

/**
 * Synchronous client for the Metadata Service, wrapped with Resilience4j.
 *
 * <p>Each call is guarded by a shared circuit breaker and retry ("metadata").
 * Client 4xx responses (404/409) are configured as ignored exceptions, so they
 * neither trip the breaker nor get retried; the fallbacks re-throw them so the
 * caller still sees the real status. Only genuine infrastructure failures
 * (timeouts, connection errors, 5xx) count and ultimately surface as
 * {@link MetadataUnavailableException} (HTTP 503).
 */
@Component
public class MetadataClient {

    private final RestClient restClient;

    public MetadataClient(RestClient metadataRestClient) {
        this.restClient = metadataRestClient;
    }

    @Retry(name = "metadata")
    @CircuitBreaker(name = "metadata", fallbackMethod = "createFallback")
    public CreateFileResponse create(Long sizeBucket, String notifyEmail) {
        return restClient.post()
                .uri("/api/v1/files")
                .contentType(MediaType.APPLICATION_JSON)
                .body(new CreateFileRequest(sizeBucket, notifyEmail))
                .retrieve()
                .body(CreateFileResponse.class);
    }

    @Retry(name = "metadata")
    @CircuitBreaker(name = "metadata", fallbackMethod = "claimFallback")
    public ClaimResponse claim(UUID fileId) {
        return restClient.post()
                .uri("/api/v1/files/{id}/claim", fileId)
                .retrieve()
                .body(ClaimResponse.class);
    }

    @Retry(name = "metadata")
    @CircuitBreaker(name = "metadata", fallbackMethod = "shredFallback")
    public void shred(UUID fileId) {
        restClient.post()
                .uri("/api/v1/files/{id}/shred", fileId)
                .retrieve()
                .toBodilessEntity();
    }

    // --- Fallbacks: pass through real client errors, wrap infrastructure ones ---

    private CreateFileResponse createFallback(Long sizeBucket, String notifyEmail, Throwable t) throws Throwable {
        throw translate("create", t);
    }

    private ClaimResponse claimFallback(UUID fileId, Throwable t) throws Throwable {
        throw translate("claim", t);
    }

    private void shredFallback(UUID fileId, Throwable t) throws Throwable {
        throw translate("shred", t);
    }

    private Throwable translate(String operation, Throwable t) {
        if (t instanceof HttpClientErrorException) {
            return t; // 404 / 409 are legitimate responses, relayed as-is
        }
        return new MetadataUnavailableException(operation, t);
    }
}
