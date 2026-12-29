package com.stadiumrush.notification;

import com.stadiumrush.notification.client.KeycloakClient;

import com.stadiumrush.notification.messaging.TicketListener;
import com.stadiumrush.notification.model.DeliveryStatus;
import com.stadiumrush.notification.repository.DeliveryAttemptRepository;
import com.stadiumrush.notification.repository.NotificationRepository;
import com.stadiumrush.notification.service.EmailService;
import com.stadiumrush.notification.service.NotificationService;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.amqp.core.Message;
import java.time.Instant;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.mail.MailSendException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@DataJpaTest(showSql = false)
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class TicketNotificationTest {
    private final JavaMailSender mail = mock(JavaMailSender.class);
    private final KeycloakClient recipients = mock(KeycloakClient.class);
    @Autowired
    private NotificationRepository repository;
    @Autowired
    private DeliveryAttemptRepository attempts;
    private NotificationService notification;
    private TicketListener listener;

    @BeforeEach
    void setUp() {
        repository.deleteAll();
        attempts.deleteAll();
        notification = worker();
        listener = new TicketListener(notification);
    }

    private final Message message = new Message("""
            {"userId":"user-123","ticketNumber":"SR-001"}
            """.getBytes());

    private NotificationService worker() {
        return new NotificationService(repository, attempts, recipients,
                new EmailService(mail, "sender@example.invalid", "http://localhost:4200"));
    }

    @Test
    void waitsForMissingRecipientWithoutSendingMail() {
        listener.onTicketIssued(message);
        notification.deliverPending();
        verifyNoInteractions(mail);
        assertEquals(1, repository.findById("SR-001").orElseThrow().getAttempts());
    }

    @Test
    void keepsTheHistoryAndRetriesOnRequest() {
        when(recipients.emailFor("user-123")).thenReturn(Optional.empty(), Optional.of("fan@example.org"));
        listener.onTicketIssued(message);
        assertEquals(DeliveryStatus.PENDING, notification.history().getFirst().getStatus());

        notification.deliverPending();
        assertEquals(DeliveryStatus.FAILED, notification.history().getFirst().getStatus());
        assertEquals("NO_VERIFIED_EMAIL", notification.history().getFirst().getLastError());

        assertTrue(notification.retryNow("SR-001"));
        notification.deliverPending();
        assertEquals(DeliveryStatus.SENT, notification.historyOf("user-123").getFirst().getStatus());
        assertEquals(2, notification.attempts("SR-001").size());
        assertNull(notification.attempts("SR-001").getFirst().getError());
        assertFalse(notification.retryNow("SR-001"));
        assertTrue(notification.historyOf("someone-else").isEmpty());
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
        var pending = repository.findById("SR-001").orElseThrow();
        assertTrue(pending.getNextAttempt().isAfter(Instant.now()));
        pending.scheduleRetry(Instant.EPOCH);
        repository.save(pending);
        worker().deliverPending();
        new TicketListener(worker()).onTicketIssued(message);
        worker().deliverPending();
        verify(mail, times(2)).send(argThat((SimpleMailMessage m) ->
                m.getTo()[0].equals("fan@example.org") && m.getText().contains("SR-001")));
        assertEquals(1, repository.count());
        assertNotNull(repository.findById("SR-001").orElseThrow().getSentAt());
    }
}
