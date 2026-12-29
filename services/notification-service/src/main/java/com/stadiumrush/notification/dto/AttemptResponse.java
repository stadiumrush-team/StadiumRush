package com.stadiumrush.notification.dto;

import com.stadiumrush.notification.model.DeliveryAttempt;
import java.time.Instant;

public record AttemptResponse(Instant attemptedAt, String error) {
    public static AttemptResponse from(DeliveryAttempt attempt) {
        return new AttemptResponse(attempt.getAttemptedAt(), attempt.getError());
    }
}
