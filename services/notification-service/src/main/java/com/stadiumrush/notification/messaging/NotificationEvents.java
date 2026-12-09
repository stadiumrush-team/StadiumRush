package com.stadiumrush.notification.messaging;

import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.stadiumrush.common.events.TicketIssued;
import com.stadiumrush.common.events.Topics;
import com.stadiumrush.notification.domain.NotificationService;
import com.stadiumrush.notification.domain.ProcessedEventRepository;

@Component
class NotificationEvents {

    private final NotificationService notifications;
    private final ProcessedEventRepository processed;

    NotificationEvents(NotificationService notifications, ProcessedEventRepository processed) {
        this.notifications = notifications;
        this.processed = processed;
    }

    @KafkaListener(topics = Topics.TICKET_ISSUED)
    @Transactional
    void onTicketIssued(TicketIssued event) {
        if (processed.markProcessed(event.eventId(), "notification-service")) {
            notifications.onTicketIssued(event);
        }
    }

    @Scheduled(fixedDelayString = "${stadiumrush.retry.interval:30s}")
    void retryFailed() {
        notifications.retryFailed();
    }
}
