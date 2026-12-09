package com.stadiumrush.common.events;

import java.util.UUID;

public record PaymentRefused(UUID eventId, UUID paymentId, UUID reservationId, String reason) {
}
