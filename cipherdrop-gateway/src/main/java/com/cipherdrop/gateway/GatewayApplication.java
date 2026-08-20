package com.cipherdrop.gateway;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * API Gateway &mdash; the single, secured front door.
 *
 * Routes public traffic to the Transfer Service, validates JWTs on uploads,
 * and applies Redis-backed rate limiting. The Metadata Service is never exposed
 * here; it stays internal and is only called service-to-service.
 */
@SpringBootApplication
public class GatewayApplication {

    public static void main(String[] args) {
        SpringApplication.run(GatewayApplication.class, args);
    }
}
