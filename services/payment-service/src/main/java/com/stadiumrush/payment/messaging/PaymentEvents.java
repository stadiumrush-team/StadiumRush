package com.stadiumrush.payment.messaging;

import java.math.BigDecimal;
import java.util.UUID;

// Contenu JSON des événements échangés sur Kafka (mêmes contrats que BookingEvents dans booking-service)
public final class PaymentEvents {

    private PaymentEvents() {
    }

    // Publié sur payment-completed
    public record PaymentCompleted(
            UUID reservationId,
            String paymentReference,
            BigDecimal amount,
            String currency) {
    }

    // Publié sur payment-failed
    public record PaymentFailed(
            UUID reservationId,
            String paymentReference,
            String reason) {
    }

    // Reçu sur booking-refund-requested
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
