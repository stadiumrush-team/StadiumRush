package com.stadiumrush.common.events;

import java.util.UUID;

/** Published by Booking Service when a payment succeeded after the seat lock expired (RG09). */
public record RefundRequested(UUID eventId, UUID reservationId, UUID paymentId, String reason) {
}
