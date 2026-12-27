package com.stadiumrush.notification;

import com.stadiumrush.notification.client.KeycloakClient;

import com.stadiumrush.notification.messaging.TicketListener;
import com.stadiumrush.notification.repository.NotificationRepository;
import com.stadiumrush.notification.service.EmailService;
import com.stadiumrush.notification.service.NotificationService;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.amqp.core.Message;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.embedded.EmbeddedDatabaseBuilder;
import org.springframework.jdbc.datasource.embedded.EmbeddedDatabaseType;
import org.springframework.mail.MailSendException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class TicketNotificationTest {
    private final JavaMailSender mail = mock(JavaMailSender.class);
    private final KeycloakClient recipients = mock(KeycloakClient.class);
    private final JdbcTemplate db = new JdbcTemplate(new EmbeddedDatabaseBuilder().generateUniqueName(true)
            .setType(EmbeddedDatabaseType.H2).addScript("schema.sql").build());
    private final NotificationRepository repository = new NotificationRepository(db);
    private final NotificationService notification = worker();
    private final TicketListener listener = new TicketListener(notification);
    private final Message message = new Message("""
            {"userId":"user-123","ticketNumber":"SR-001"}
            """.getBytes());

    private NotificationService worker() {
        return new NotificationService(repository, recipients, new EmailService(mail, "sender@example.invalid"));
    }

    @Test
    void waitsForMissingRecipientWithoutSendingMail() {
        listener.onTicketIssued(message);
        notification.deliverPending();
        verifyNoInteractions(mail);
        assertEquals(1, db.queryForObject("SELECT attempts FROM confirmations", Integer.class));
    }

    @Test
    void rejectsIncompleteEvents() {
        assertThrows(AmqpRejectAndDontRequeueException.class,
                () -> listener.onTicketIssued(new Message("{}".getBytes())));
        verifyNoInteractions(mail);
    }

    @Test
    void retriesAfterFailureAndIgnoresRepeatedEventsEvenAfterRestart() {
        when(recipients.emailFor("user-123")).thenReturn(Optional.of("fan@example.org"));
        doThrow(new MailSendException("offline")).doNothing().when(mail).send(any(SimpleMailMessage.class));
        listener.onTicketIssued(message);
        notification.deliverPending();
        notification.deliverPending();
        verify(mail).send(any(SimpleMailMessage.class));
        db.update("UPDATE confirmations SET next_attempt=CURRENT_TIMESTAMP");
        worker().deliverPending();
        new TicketListener(worker()).onTicketIssued(message);
        worker().deliverPending();
        verify(mail, times(2)).send(argThat((SimpleMailMessage m) ->
                m.getTo()[0].equals("fan@example.org") && m.getText().contains("SR-001")));
        assertTrue(repository.exists("SR-001"));
    }
}
