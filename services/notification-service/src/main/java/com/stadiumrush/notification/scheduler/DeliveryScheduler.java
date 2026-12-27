package com.stadiumrush.notification.scheduler;

import com.stadiumrush.notification.service.NotificationService;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class DeliveryScheduler {
    private final NotificationService notifications;

    public DeliveryScheduler(NotificationService notifications) {
        this.notifications = notifications;
    }

    @Scheduled(fixedDelayString = "${notification.delivery-ms:5000}")
    public void sendDueEmails() {
        notifications.deliverPending();
    }
}
