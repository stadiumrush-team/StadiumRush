package com.stadiumrush.notification.repository;

import com.stadiumrush.notification.model.Notification;
import java.time.Instant;
import java.util.List;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Transactional;

public interface NotificationRepository extends JpaRepository<Notification, String> {
    List<Notification> findTop25BySentAtIsNullAndNextAttemptLessThanEqualOrderByNextAttemptAsc(Instant now);

    @Query("select n from Notification n order by coalesce(n.sentAt, n.nextAttempt) desc")
    List<Notification> findRecent(Limit limit);

    @Query("select n from Notification n where n.userId = :userId order by coalesce(n.sentAt, n.nextAttempt) desc")
    List<Notification> findByUser(String userId);

    // One statement, so an email sent at the same moment is never marked as unsent again
    @Transactional
    @Modifying
    @Query("update Notification n set n.nextAttempt = :time where n.ticketNumber = :ticketNumber and n.sentAt is null")
    int rescheduleUnsent(String ticketNumber, Instant time);
}
