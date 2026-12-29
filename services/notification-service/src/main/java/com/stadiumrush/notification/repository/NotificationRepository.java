package com.stadiumrush.notification.repository;

import com.stadiumrush.notification.model.Notification;
import java.time.Instant;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface NotificationRepository extends JpaRepository<Notification, String> {
    List<Notification> findTop25BySentAtIsNullAndNextAttemptLessThanEqualOrderByNextAttemptAsc(Instant now);
}
