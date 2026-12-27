package com.stadiumrush.notification;

import java.time.Instant;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

@Component
@EnableScheduling
class TicketNotification {
    private static final Logger log = LoggerFactory.getLogger(TicketNotification.class);
    private final JsonMapper json = JsonMapper.builder().build();
    private final RecipientLookup recipients;
    private final JavaMailSender mail;
    private final String from;
    private final JdbcTemplate db;

    TicketNotification(RecipientLookup recipients, JavaMailSender mail,
                       @Value("${notification.mail-from}") String from, JdbcTemplate db) {
        this.recipients = recipients;
        this.mail = mail;
        this.from = from;
        this.db = db;
    }

    @RabbitListener(queues = RabbitQueues.TICKET_QUEUE)
    void onTicketIssued(Message message) {
        var event = json.readValue(message.getBody(), TicketIssued.class);
        if (event == null || invalid(event.userId()) || invalid(event.ticketNumber())) {
            throw new AmqpRejectAndDontRequeueException("Invalid ticket event");
        }
        try {
            db.update("INSERT INTO confirmations(ticket_code, user_id) VALUES (?, ?)",
                    event.ticketNumber(), event.userId());
        } catch (DuplicateKeyException duplicate) {
            log.debug("Ticket already recorded");
        }
    }

    boolean recorded(String code) {
        return Boolean.TRUE.equals(db.queryForObject(
                "SELECT EXISTS(SELECT 1 FROM confirmations WHERE ticket_code = ?)", Boolean.class, code));
    }

    @Scheduled(fixedDelayString = "${notification.delivery-ms:5000}")
    void deliverPending() {
        var pending = db.query("""
                SELECT ticket_code, user_id, attempts FROM confirmations
                WHERE sent_at IS NULL AND next_attempt <= CURRENT_TIMESTAMP
                ORDER BY next_attempt LIMIT 25
                """, (row, i) -> new Pending(row.getString(1), row.getString(2), row.getInt(3)));
        for (var ticket : pending) {
            try {
                String email = recipients.emailFor(ticket.userId()).orElseThrow();
                var confirmation = new SimpleMailMessage();
                confirmation.setFrom(from);
                confirmation.setTo(email);
                confirmation.setSubject("Votre billet StadiumRush");
                confirmation.setText("Votre billet est confirmé. Numéro : " + ticket.code());
                mail.send(confirmation);
            } catch (RuntimeException failure) {
                long seconds = Math.min(3600, 30L << Math.min(ticket.attempts(), 7));
                db.update("UPDATE confirmations SET attempts=attempts+1, next_attempt=? WHERE ticket_code=?",
                        Instant.now().plusSeconds(seconds), ticket.code());
                log.warn("Confirmation delayed for {}s ({})", seconds, failure.getClass().getSimpleName());
                continue;
            }
            db.update("UPDATE confirmations SET sent_at=CURRENT_TIMESTAMP WHERE ticket_code=?", ticket.code());
        }
    }

    private static boolean invalid(String value) {
        return value == null || value.isBlank() || value.length() > 150;
    }

    record TicketIssued(String userId, String ticketNumber) {}
    private record Pending(String code, String userId, int attempts) {}
}
