package com.stadiumrush.common.events;

import java.math.BigDecimal;
import java.util.UUID;

public record BookingConfirmed(UUID eventId, UUID reservationId, String clientId, String clientEmail,
                               Long matchId, Long seatId, BigDecimal amount) {
}
