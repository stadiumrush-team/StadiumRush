package com.stadiumrush.booking.client;

import java.math.BigDecimal;
import java.util.UUID;

// Contrat d'appel vers le Payment Service (protégé par Resilience4j)
public interface PaymentClient {

    PaymentResult charge(PaymentChargeRequest request);

    enum PaymentOutcome {
        SUCCEEDED,
        REFUSED,
        UNAVAILABLE
    }

    record PaymentChargeRequest(
            UUID reservationId,
            Long matchId,
            Long seatId,
            String customerId,
            BigDecimal amount,
            String currency,
            String scenario) {
    }

    record PaymentResult(
            PaymentOutcome outcome,
            String reference,
            String message) {
    }
}
