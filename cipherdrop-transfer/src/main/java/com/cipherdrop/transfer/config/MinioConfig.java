package com.cipherdrop.transfer.config;

import io.minio.MinioClient;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Wires the MinIO (S3-compatible) client used for blob storage.
 */
@Configuration
public class MinioConfig {

    @Bean
    public MinioClient minioClient(
            @Value("${cipherdrop.minio.endpoint}") String endpoint,
            @Value("${cipherdrop.minio.access-key}") String accessKey,
            @Value("${cipherdrop.minio.secret-key}") String secretKey) {
        return MinioClient.builder()
                .endpoint(endpoint)
                .credentials(accessKey, secretKey)
                .build();
    }
}
