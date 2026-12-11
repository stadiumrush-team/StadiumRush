package com.stadiumrush.notification;

import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

@Component
class TicketNotification {
    private final JsonMapper json = JsonMapper.builder().build();
    private final RecipientLookup recipients;
    private final JavaMailSender mail;
    private final String from;

    TicketNotification(RecipientLookup recipients, JavaMailSender mail,
                       @Value("${notification.mail-from}") String from) {
        this.recipients = recipients;
        this.mail = mail;
        this.from = from;
    }

    @RabbitListener(queues = RabbitQueues.TICKET_QUEUE)
    void onTicketIssued(Message message) {
        var event = json.readValue(message.getBody(), TicketIssued.class);
        if (event == null || blank(event.userId()) || blank(event.ticketNumber())) {
            throw new AmqpRejectAndDontRequeueException("Ticket event requires a user ID and ticket number.");
        }

        var recipient = recipients.emailFor(event.userId())
                .filter(email -> !email.isBlank())
                .orElseThrow(() -> new AmqpRejectAndDontRequeueException("Recipient email is unavailable."));
        var confirmation = new SimpleMailMessage();
        confirmation.setFrom(from);
        confirmation.setTo(recipient);
        confirmation.setSubject("Votre billet StadiumRush");
        confirmation.setText("Votre billet est confirmé. Numéro : " + event.ticketNumber());
        mail.send(confirmation);
    }

    private static boolean blank(String value) {
        return value == null || value.isBlank();
    }

    record TicketIssued(String userId, String ticketNumber) {}
}
