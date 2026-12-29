package com.stadiumrush.notification.repository;

import com.stadiumrush.notification.model.DeliveryAttempt;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DeliveryAttemptRepository extends JpaRepository<DeliveryAttempt, Long> {
    List<DeliveryAttempt> findByTicketNumberOrderByIdDesc(String ticketNumber);
}
