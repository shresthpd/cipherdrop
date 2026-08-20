package com.cipherdrop.notification;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Notification Service &mdash; decoupled side effects.
 *
 * Consumes {@code file.downloaded} events and emails the sender. Kept separate
 * so slow or failing email delivery never touches the download path.
 */
@SpringBootApplication
public class NotificationApplication {

    public static void main(String[] args) {
        SpringApplication.run(NotificationApplication.class, args);
    }
}
