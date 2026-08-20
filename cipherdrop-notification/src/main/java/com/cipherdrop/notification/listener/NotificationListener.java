package com.cipherdrop.notification.listener;

import com.cipherdrop.notification.notify.NotificationSender;
import com.cipherdrop.shared.event.EventNames;
import com.cipherdrop.shared.event.FileEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

/**
 * Consumes {@code file.downloaded} events and sends a notification email.
 * Failures propagate so the retry policy applies; after retries the message is
 * dropped (a lost notification must never block or corrupt anything).
 */
@Component
public class NotificationListener {

    private static final Logger log = LoggerFactory.getLogger(NotificationListener.class);

    private final NotificationSender sender;
    private final IdempotencyGuard idempotencyGuard;

    public NotificationListener(NotificationSender sender, IdempotencyGuard idempotencyGuard) {
        this.sender = sender;
        this.idempotencyGuard = idempotencyGuard;
    }

    @RabbitListener(queues = EventNames.NOTIFICATION_QUEUE)
    public void onEvent(FileEvent event) {
        if (idempotencyGuard.alreadyProcessed(event.eventId())) {
            log.info("Skipping duplicate event {} ({})", event.eventId(), event.type());
            return;
        }
        if (EventNames.FILE_DOWNLOADED.equals(event.type())) {
            sender.sendDownloadNotice(event.fileId(), event.occurredAt(), event.notifyEmail());
            log.info("Sent download notification for file {}", event.fileId());
        } else {
            log.warn("Ignoring unhandled event type {}", event.type());
        }
        idempotencyGuard.markProcessed(event.eventId());
    }
}
