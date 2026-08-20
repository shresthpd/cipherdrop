package com.cipherdrop.shared.event;

/**
 * RabbitMQ exchange and routing keys for domain events. Consumed from Phase 5
 * onward by the Shredder and Notification services. Only small event messages
 * ever flow through the broker &mdash; never file bytes.
 */
public final class EventNames {

    private EventNames() {
    }

    /** Topic exchange all CipherDrop domain events are published to. */
    public static final String EXCHANGE = "cipherdrop.events";

    /**
     * Exchange for scheduling the delayed 24h expiry. Messages published here
     * land in {@link #TTL_WAIT_QUEUE}, sit for their TTL, then dead-letter to
     * {@link #EXCHANGE} with routing key {@link #FILE_EXPIRE}.
     */
    public static final String DELAY_EXCHANGE = "cipherdrop.delay";

    /** Holding queue that delays messages via per-message TTL + dead-lettering. */
    public static final String TTL_WAIT_QUEUE = "cipherdrop.ttl-wait";

    /** Queue the Shredder Service consumes (expiry + blob deletion). */
    public static final String SHREDDER_QUEUE = "cipherdrop.shredder";

    /** Queue the Notification Service consumes (download notifications). */
    public static final String NOTIFICATION_QUEUE = "cipherdrop.notification";

    /** Dead-letter exchange for messages that exhaust their retries. */
    public static final String DLX = "cipherdrop.dlx";
    public static final String SHREDDER_DLQ = "cipherdrop.shredder.dlq";
    public static final String NOTIFICATION_DLQ = "cipherdrop.notification.dlq";

    public static final String FILE_CREATED = "file.created";
    public static final String FILE_CLAIMED = "file.claimed";
    public static final String FILE_DOWNLOADED = "file.downloaded";
    public static final String FILE_SHREDDED = "file.shredded";
    public static final String FILE_EXPIRE = "file.expire";
    public static final String BLOB_DELETE = "blob.delete";
}
