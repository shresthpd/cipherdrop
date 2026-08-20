package com.cipherdrop.shredder;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

import java.util.TimeZone;

/**
 * Shredder Service &mdash; event-driven destruction and cleanup.
 *
 * Consumes RabbitMQ events to crypto-shred keys (on 24h expiry) and delete
 * blobs (after download or expiry), and runs a periodic reconciliation sweep to
 * remove orphaned blobs. A pure reactor: it has no public API of its own.
 */
@SpringBootApplication
@EnableScheduling
public class ShredderApplication {

    public static void main(String[] args) {
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"));
        SpringApplication.run(ShredderApplication.class, args);
    }
}
