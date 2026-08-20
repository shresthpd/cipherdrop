package com.cipherdrop.transfer;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Transfer Service &mdash; the streaming hot path.
 *
 * The only service that touches file bytes. It streams uploads/downloads with
 * constant memory (one part at a time), wraps the blob in a server-side
 * envelope for encryption at rest, and calls the Metadata Service to create
 * records, claim the one-time download, and crypto-shred afterwards.
 */
@SpringBootApplication
public class TransferApplication {

    public static void main(String[] args) {
        SpringApplication.run(TransferApplication.class, args);
    }
}
