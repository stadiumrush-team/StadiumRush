package com.stadiumrush.notification;

import java.nio.charset.StandardCharsets;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.amqp.core.Message;
import org.springframework.mail.javamail.JavaMailSender;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class TicketNotificationTest {
    @Test
    void rejectsEventWithoutSendingEmailWhenRecipientIsMissing() {
        var mail = mock(JavaMailSender.class);
        var recipients = mock(RecipientLookup.class);
        when(recipients.emailFor("user-123")).thenReturn(Optional.empty());
        var notification = new TicketNotification(recipients, mail, "sender@example.invalid");
        var body = "{\"userId\":\"user-123\",\"ticketNumber\":\"SR-001\"}";
        var message = new Message(body.getBytes(StandardCharsets.UTF_8));

        var failure = assertThrows(AmqpRejectAndDontRequeueException.class,
                () -> notification.onTicketIssued(message));

        assertEquals("Recipient email is unavailable.", failure.getMessage());
        verifyNoInteractions(mail);
    }
}
