package com.stadiumrush.common.events;

import java.time.Instant;
import java.util.UUID;

public record TicketIssued(UUID eventId, UUID ticketId, String ticketCode, UUID reservationId, String clientEmail,
                           String matchLabel, String stadiumName, String seatLabel, Instant issuedAt) {
}
