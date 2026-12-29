package com.stadiumrush.notification.service;

import com.stadiumrush.notification.client.KeycloakClient;
import com.stadiumrush.notification.model.Notification;
import com.stadiumrush.notification.model.TicketIssued;
import com.stadiumrush.notification.repository.NotificationRepository;
import java.time.Instant;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

@Service
public class NotificationService {
    private static final Logger log = LoggerFactory.getLogger(NotificationService.class);
    private final NotificationRepository repository;
    private final KeycloakClient recipients;
    private final EmailService emails;

    public NotificationService(NotificationRepository repository, KeycloakClient recipients, EmailService emails) {
        this.repository = repository;
        this.recipients = recipients;
        this.emails = emails;
    }

    public void register(TicketIssued ticket) {
        repository.saveIfNew(ticket.ticketNumber(), ticket.userId());
    }

    public void deliverPending() {
        for (Notification notification : repository.findDue()) {
            deliver(notification);
        }
    }

    private void deliver(Notification notification) {
        try {
            Optional<String> address = recipients.emailFor(notification.userId());
            if (address.isEmpty()) {
                retryLater(notification, "No verified email");
                return;
            }
            emails.sendConfirmation(address.get(), notification.ticketNumber());
        } catch (RuntimeException failure) {
            retryLater(notification, failure.getClass().getSimpleName());
            return;
        }
        repository.markSent(notification.ticketNumber());
    }

    private void retryLater(Notification notification, String reason) {
        long delay = retryDelaySeconds(notification.attempts());
        repository.scheduleRetry(notification.ticketNumber(), Instant.now().plusSeconds(delay));
        log.warn("Retrying confirmation in {} seconds ({})", delay, reason);
    }

    static long retryDelaySeconds(int previousFailures) {
        long seconds = 30;
        for (int i = 0; i < previousFailures && seconds < 3600; i++) {
            seconds = seconds * 2;
        }
        return Math.min(seconds, 3600);
    }
}
