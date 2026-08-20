package com.cipherdrop.transfer.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.http.client.ClientHttpRequestFactoryBuilder;
import org.springframework.boot.http.client.ClientHttpRequestFactorySettings;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.ClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

import java.time.Duration;

/**
 * REST client to the Metadata Service, with bounded connect/read timeouts so a
 * hung Metadata can never tie up Transfer threads indefinitely (the timeout is
 * what makes the circuit breaker and retry meaningful).
 */
@Configuration
public class MetadataClientConfig {

    @Bean
    public RestClient metadataRestClient(
            RestClient.Builder builder,
            @Value("${cipherdrop.metadata.base-url}") String baseUrl) {
        // Use the auto-configured builder so it carries the observation/tracing
        // interceptors that propagate the trace context downstream.
        ClientHttpRequestFactorySettings settings = ClientHttpRequestFactorySettings.defaults()
                .withConnectTimeout(Duration.ofSeconds(2))
                .withReadTimeout(Duration.ofSeconds(5));
        ClientHttpRequestFactory factory = ClientHttpRequestFactoryBuilder.detect().build(settings);
        return builder
                .baseUrl(baseUrl)
                .requestFactory(factory)
                .build();
    }
}
