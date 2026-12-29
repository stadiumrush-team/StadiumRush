package com.stadiumrush.notification.service;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;

class NotificationServiceTest {
    @Test
    void doublesTheRetryDelayUpToOneHour() {
        assertEquals(30, NotificationService.retryDelaySeconds(0));
        assertEquals(60, NotificationService.retryDelaySeconds(1));
        assertEquals(120, NotificationService.retryDelaySeconds(2));
        assertEquals(3600, NotificationService.retryDelaySeconds(100));
    }
}
