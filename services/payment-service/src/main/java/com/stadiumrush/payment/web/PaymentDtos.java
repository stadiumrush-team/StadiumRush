package com.stadiumrush.payment.web;

import com.stadiumrush.payment.domain.Payment;
import com.stadiumrush.payment.domain.PaymentAttempt;
import com.stadiumrush.payment.domain.PaymentLedger.ChargeCommand;
import com.stadiumrush.payment.domain.PaymentStatus;
import com.stadiumrush.payment.domain.Refund;
import com.stadiumrush.payment.domain.SimulationScenario;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public final class PaymentDtos {

    private PaymentDtos() {
    }

    // Demande envoyée par booking-service (même contrat que PaymentClient.PaymentChargeRequest)
    public record ChargeRequest(
            @NotNull UUID reservationId,
            Long matchId,
            Long seatId,
            @NotBlank String customerId,
            @NotNull @Positive BigDecimal amount,
            @NotBlank String currency,
            String scenario) {

        public ChargeCommand toCommand(String idempotencyKey) {
            String key = idempotencyKey != null && !idempotencyKey.isBlank()
                    ? idempotencyKey.trim()
                    : reservationId.toString();
            return new ChargeCommand(reservationId, key, matchId, seatId, customerId, amount, currency);
        }
    }

    // Réponse lue par booking-service : status, reference et message
    public record ChargeResponse(
            UUID paymentId,
            UUID reservationId,
            PaymentStatus status,
            String reference,
            String message) {

        public static ChargeResponse from(Payment payment) {
            String message = payment.getStatus().isInProgress()
                    ? "Paiement en cours de vérification. Réessayez dans quelques secondes, vous ne serez pas débité deux fois."
                    : payment.getMessage();
            return new ChargeResponse(payment.getId(), payment.getReservationId(), payment.getStatus(),
                    payment.getReference(), message);
        }
    }

    public record PaymentResponse(
            UUID id,
            UUID reservationId,
            Long matchId,
            Long seatId,
            String customerId,
            BigDecimal amount,
            String currency,
            PaymentStatus status,
            String reference,
            String message,
            Instant createdAt,
            Instant updatedAt) {

        public static PaymentResponse from(Payment payment) {
            return new PaymentResponse(payment.getId(), payment.getReservationId(), payment.getMatchId(),
                    payment.getSeatId(), payment.getCustomerId(), payment.getAmount(), payment.getCurrency(),
                    payment.getStatus(), payment.getReference(), payment.getMessage(),
                    payment.getCreatedAt(), payment.getUpdatedAt());
        }
    }

    // Vue ADMIN : le paiement avec son scénario et toutes ses tentatives
    public record AdminPaymentResponse(
            PaymentResponse payment,
            SimulationScenario scenario,
            List<AttemptResponse> attempts) {

        public static AdminPaymentResponse from(Payment payment) {
            return new AdminPaymentResponse(PaymentResponse.from(payment), payment.getScenario(),
                    payment.getAttempts().stream().map(AttemptResponse::from).toList());
        }
    }

    public record AttemptResponse(Instant attemptedAt, PaymentStatus result, Long durationMs) {

        public static AttemptResponse from(PaymentAttempt attempt) {
            return new AttemptResponse(attempt.getAttemptedAt(), attempt.getResult(), attempt.getDurationMs());
        }
    }

    public record RefundResponse(
            UUID id,
            UUID reservationId,
            String paymentReference,
            BigDecimal amount,
            String currency,
            String reason,
            Instant refundedAt) {

        public static RefundResponse from(Refund refund) {
            Payment payment = refund.getPayment();
            return new RefundResponse(refund.getId(), payment.getReservationId(), payment.getReference(),
                    refund.getAmount(), payment.getCurrency(), refund.getReason(), refund.getRefundedAt());
        }
    }

    public record ScenarioRequest(@NotBlank String scenario) {
    }

    public record ScenarioResponse(SimulationScenario scenario) {
    }
}
