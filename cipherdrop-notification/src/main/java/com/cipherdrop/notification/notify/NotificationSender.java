package com.cipherdrop.notification.notify;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.UUID;

/**
 * Sends the "your file was downloaded" email.
 *
 * <p>The recipient is configurable. In production the uploader's address would
 * be captured from the authenticated upload and carried on the event; here a
 * configured address keeps the pipeline runnable and verifiable.
 */
@Component
public class NotificationSender {

    private final JavaMailSender mailSender;
    private final String from;
    private final String recipient;

    public NotificationSender(JavaMailSender mailSender,
                              @Value("${cipherdrop.notification.from}") String from,
                              @Value("${cipherdrop.notification.recipient}") String recipient) {
        this.mailSender = mailSender;
        this.from = from;
        this.recipient = recipient;
    }

    public void sendDownloadNotice(UUID fileId, Instant when, String notifyEmail) {
        String to = (notifyEmail != null && !notifyEmail.isBlank()) ? notifyEmail : recipient;
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(from);
        message.setTo(to);
        message.setSubject("Your CipherDrop file was downloaded");
        message.setText("The file " + fileId + " was downloaded at " + when
                + " and has now been permanently destroyed.\n\n— CipherDrop");
        mailSender.send(message);
    }
}
