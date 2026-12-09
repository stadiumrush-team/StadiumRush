package com.stadiumrush.common.events;

import java.math.BigDecimal;
import java.util.UUID;

public record PaymentSucceeded(UUID eventId, UUID paymentId, UUID reservationId, BigDecimal amount) {
}
