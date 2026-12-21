package com.stadiumrush.booking.messaging;

import com.stadiumrush.booking.domain.BookingStatus;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

// Contenu JSON des événements échangés sur Kafka
public final class BookingEvents {

    private BookingEvents() {
    }

    // Reçu sur seat-released (même contrat que SeatEvents.SeatReleased)
    public record SeatReleased(
            Long matchId,
            Long seatId,
            UUID reservationId) {
    }

    // Reçu sur payment-completed
    public record PaymentCompleted(
            UUID reservationId,
            String paymentReference,
            BigDecimal amount,
            String currency) {
    }

    // Reçu sur payment-failed
    public record PaymentFailed(
            UUID reservationId,
            String paymentReference,
            String reason) {
    }

    // Publié sur booking-confirmed (consommé par ticket-service et notification-service)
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

    // Publié sur booking-cancelled (annulation, échec de paiement ou expiration)
    public record BookingCancelled(
            UUID reservationId,
            Long matchId,
            Long seatId,
            String customerId,
            String reason,
            BookingStatus status) {
    }

    // Publié sur booking-refund-requested quand un paiement réussit après expiration du blocage (F06)
    public record BookingRefundRequested(
            UUID reservationId,
            Long matchId,
            Long seatId,
            String customerId,
            String paymentReference,
            BigDecimal amount,
            String currency,
            String reason) {
    }
}
