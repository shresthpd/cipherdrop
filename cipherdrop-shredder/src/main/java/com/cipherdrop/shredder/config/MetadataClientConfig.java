package com.cipherdrop.shredder.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestClient;

@Configuration
public class MetadataClientConfig {

    @Bean
    public RestClient metadataRestClient(
            RestClient.Builder builder,
            @Value("${cipherdrop.metadata.base-url}") String baseUrl) {
        // Auto-configured builder carries the tracing interceptors.
        return builder.baseUrl(baseUrl).build();
    }
}
