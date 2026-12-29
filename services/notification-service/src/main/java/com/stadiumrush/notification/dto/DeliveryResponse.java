package com.stadiumrush.notification.dto;

import com.stadiumrush.notification.model.DeliveryStatus;
import com.stadiumrush.notification.model.Notification;
import java.time.Instant;

public record DeliveryResponse(String ticketNumber, String userId, DeliveryStatus status, int attempts, Instant sentAt,
                               Instant nextAttemptAt, String lastError) {
    public static DeliveryResponse from(Notification notification) {
        boolean sent = notification.getStatus() == DeliveryStatus.SENT;
        // The entity counts failed attempts only
        return new DeliveryResponse(notification.getTicketNumber(), notification.getUserId(), notification.getStatus(),
                sent ? notification.getAttempts() + 1 : notification.getAttempts(), notification.getSentAt(),
                sent ? null : notification.getNextAttempt(), sent ? null : notification.getLastError());
    }
}
