package com.stadiumrush.ticket.messaging;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.UUID;

// Contenu JSON des événements échangés sur Kafka
public final class TicketEvents {

    private TicketEvents() {
    }

    // Reçu sur booking-confirmed (même contrat que BookingEvents.BookingConfirmed dans booking-service)
    public record BookingConfirmed(
            UUID reservationId,
            Long matchId,
            Long seatId,
            String seatLabel,
            String sectionCode,
            String customerId,
            BigDecimal amount,
            String currency,
            String paymentReference,
            LocalDateTime confirmedAt) {
    }

    // Publié sur ticket-issued (consommé par Notification Service)
    public record TicketIssued(
            UUID ticketId,
            String ticketCode,
            UUID reservationId,
            Long matchId,
            Long seatId,
            String seatLabel,
            String sectionCode,
            String customerId,
            String qrCode,
            Instant issuedAt) {
    }
}
