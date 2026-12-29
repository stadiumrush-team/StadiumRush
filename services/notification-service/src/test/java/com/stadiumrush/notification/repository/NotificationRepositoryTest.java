package com.stadiumrush.notification.repository;

import com.stadiumrush.notification.model.Notification;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;

import static org.junit.jupiter.api.Assertions.assertEquals;

@DataJpaTest(showSql = false)
class NotificationRepositoryTest {
    @Autowired
    private NotificationRepository repository;

    @Test
    void selectsAtMost25UnsentNotificationsInRetryOrder() {
        Instant now = Instant.parse("2026-12-01T12:00:00Z");
        Notification sent = new Notification("sent", "client");
        sent.scheduleRetry(now.minusSeconds(60));
        sent.markSent();
        repository.save(sent);

        for (int i = 0; i <= 25; i++) {
            Notification pending = new Notification("SR-" + i, "client");
            pending.scheduleRetry(now.minusSeconds(i));
            repository.save(pending);
        }

        var batch = repository.findTop25BySentAtIsNullAndNextAttemptLessThanEqualOrderByNextAttemptAsc(now);
        assertEquals(25, batch.size());
        assertEquals("SR-25", batch.getFirst().getTicketNumber());
        assertEquals("SR-1", batch.getLast().getTicketNumber());
    }

    @Test
    void includesTheExactRetryTimeButSkipsFutureEmails() {
        Instant now = Instant.parse("2026-12-01T12:00:00Z");
        Notification pending = new Notification("SR-42", "client");
        pending.scheduleRetry(now);
        repository.save(pending);

        assertEquals(0, repository.findTop25BySentAtIsNullAndNextAttemptLessThanEqualOrderByNextAttemptAsc(now.minusSeconds(1)).size());
        assertEquals(1, repository.findTop25BySentAtIsNullAndNextAttemptLessThanEqualOrderByNextAttemptAsc(now).size());
    }
}
