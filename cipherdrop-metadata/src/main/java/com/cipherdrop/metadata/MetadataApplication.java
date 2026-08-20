package com.cipherdrop.metadata;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

import java.util.TimeZone;

/**
 * Metadata Service &mdash; the source of truth for every file's lifecycle.
 *
 * Owns the {@code files} table, the state machine, the atomic one-time claim,
 * and the envelope-key lifecycle. Other services call it synchronously (REST)
 * to create records, claim downloads and shred keys.
 */
@SpringBootApplication
public class MetadataApplication {

    public static void main(String[] args) {
        // Run in UTC. Besides being good practice for a backend (all timestamps
        // stored/compared in one zone), it stops the PostgreSQL JDBC driver from
        // forwarding a legacy host zone id (e.g. "Asia/Calcutta") that newer
        // PostgreSQL rejects.
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"));
        SpringApplication.run(MetadataApplication.class, args);
    }
}
