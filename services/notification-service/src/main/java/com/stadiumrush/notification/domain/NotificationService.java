package com.stadiumrush.notification.domain;

import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.stadiumrush.common.events.TicketIssued;
import com.stadiumrush.common.web.NotFoundException;

/** A failed email never cancels the sale (RG13): it is retried, and an admin can resend it. */
@Service
@Transactional
public class NotificationService {

    private static final Logger log = LoggerFactory.getLogger(NotificationService.class);
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm")
            .withZone(ZoneId.systemDefault());

    private final NotificationRepository notifications;
    private final JavaMailSender mail;
    private final String from;
    private final int maxAttempts;

    NotificationService(NotificationRepository notifications, JavaMailSender mail,
                        @Value("${stadiumrush.mail.from:billetterie@stadiumrush.local}") String from,
                        @Value("${stadiumrush.retry.max-attempts:3}") int maxAttempts) {
        this.notifications = notifications;
        this.mail = mail;
        this.from = from;
        this.maxAttempts = maxAttempts;
    }

    public Notification onTicketIssued(TicketIssued event) {
        var existing = notifications.findByTicketId(event.ticketId());
        if (existing.isPresent()) {
            return existing.get();
        }
        String body = """
                Bonjour,

                Votre achat est confirmé. Voici votre billet :

                  Match   : %s
                  Stade   : %s
                  Place   : %s
                  Billet  : %s
                  Émis le : %s

                Présentez ce code à l'entrée du stade.

                L'équipe StadiumRush
                """.formatted(event.matchLabel(), event.stadiumName(), event.seatLabel(), event.ticketCode(),
                DATE.format(event.issuedAt()));
        Notification n = notifications.save(new Notification(event.clientEmail(),
                "Votre billet " + event.ticketCode() + " - " + event.matchLabel(), body, event.ticketId()));
        send(n);
        return n;
    }

    public Notification retry(UUID id) {
        Notification n = get(id);
        if (n.getStatus() == NotificationStatus.SENT) {
            throw new IllegalStateException("Ce message a déjà été envoyé");
        }
        send(n);
        return n;
    }

    /** Scheduler: resends failed messages until the attempt limit is reached. */
    public void retryFailed() {
        notifications.findByStatusOrderByCreatedAtDesc(NotificationStatus.FAILED).stream()
                .filter(n -> n.getAttemptCount() < maxAttempts)
                .forEach(this::send);
    }

    private void send(Notification n) {
        if (n.getRecipientEmail() == null || n.getRecipientEmail().isBlank()) {
            n.recordAttempt(false, "Adresse email du client inconnue");
            return;
        }
        try {
            SimpleMailMessage message = new SimpleMailMessage();
            message.setFrom(from);
            message.setTo(n.getRecipientEmail());
            message.setSubject(n.getSubject());
            message.setText(n.getBody());
            mail.send(message);
            n.recordAttempt(true, null);
            log.info("Email envoyé à {} pour le billet {}", n.getRecipientEmail(), n.getTicketId());
        } catch (MailException e) {
            n.recordAttempt(false, e.getMessage());
            log.warn("Échec d'envoi à {} : {}", n.getRecipientEmail(), e.getMessage());
        }
    }

    @Transactional(readOnly = true)
    public List<Notification> list(NotificationStatus status) {
        return status == null ? notifications.findAllByOrderByCreatedAtDesc()
                : notifications.findByStatusOrderByCreatedAtDesc(status);
    }

    @Transactional(readOnly = true)
    public Notification get(UUID id) {
        return notifications.findById(id).orElseThrow(() -> new NotFoundException("Notification introuvable : " + id));
    }
}
