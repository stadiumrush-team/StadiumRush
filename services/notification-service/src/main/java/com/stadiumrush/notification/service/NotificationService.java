package com.stadiumrush.notification.service;

import com.stadiumrush.notification.client.KeycloakClient;
import com.stadiumrush.notification.model.Notification;
import com.stadiumrush.notification.model.TicketIssued;
import com.stadiumrush.notification.repository.NotificationRepository;
import java.time.Instant;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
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
        if (repository.existsById(ticket.ticketNumber())) {
            return;
        }

        try {
            repository.saveAndFlush(new Notification(ticket.ticketNumber(), ticket.userId()));
        } catch (DataIntegrityViolationException conflict) {
            // Another listener may have saved this ticket between the check and the insert.
            if (!repository.existsById(ticket.ticketNumber())) {
                throw conflict;
            }
        }
    }

    public void deliverPending() {
        var pending = repository.findTop25BySentAtIsNullAndNextAttemptLessThanEqualOrderByNextAttemptAsc(Instant.now());
        for (Notification notification : pending) {
            deliver(notification);
        }
    }

    private void deliver(Notification notification) {
        try {
            Optional<String> address = recipients.emailFor(notification.getUserId());
            if (address.isEmpty()) {
                retryLater(notification, "No verified email");
                return;
            }
            emails.sendConfirmation(address.get(), notification.getTicketNumber());
        } catch (RuntimeException failure) {
            retryLater(notification, failure.getClass().getSimpleName());
            return;
        }
        notification.markSent();
        repository.save(notification);
    }

    private void retryLater(Notification notification, String reason) {
        long delay = retryDelaySeconds(notification.getAttempts());
        notification.scheduleRetry(Instant.now().plusSeconds(delay));
        repository.save(notification);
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
