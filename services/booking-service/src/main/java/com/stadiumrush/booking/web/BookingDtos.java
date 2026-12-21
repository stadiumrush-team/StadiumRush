package com.stadiumrush.booking.web;

import com.stadiumrush.booking.domain.Booking;
import com.stadiumrush.booking.domain.BookingStatus;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.UUID;

public final class BookingDtos {

    private BookingDtos() {
    }

    // Requête de création d'une réservation (aucun montant accepté depuis le client)
    public record CreateBookingRequest(
            @NotNull Long matchId,
            @NotNull Long seatId,
            String idempotencyKey) {
    }

    // Requête optionnelle de paiement (scénario pour la démonstration F05)
    public record PayBookingRequest(
            String scenario) {
    }

    // Requête interne de confirmation après paiement
    public record ConfirmBookingRequest(
            String paymentReference) {
    }

    // Requête interne d'échec de paiement
    public record FailBookingRequest(
            String paymentReference,
            String reason) {
    }

    // Représentation d'une réservation retournée par l'API (avec temps restant calculé côté serveur)
    public record BookingResponse(
            UUID id,
            Long matchId,
            Long seatId,
            String seatLabel,
            String sectionCode,
            String customerId,
            BigDecimal amount,
            String currency,
            BookingStatus status,
            LocalDateTime lockExpiresAt,
            long remainingSeconds,
            LocalDateTime serverTime,
            String paymentReference,
            String failureReason,
            LocalDateTime createdAt,
            LocalDateTime updatedAt) {

        public static BookingResponse from(Booking booking) {
            LocalDateTime now = LocalDateTime.now();
            long remaining = 0L;
            if (booking.getStatus() == BookingStatus.PENDING_PAYMENT && booking.getLockExpiresAt() != null) {
                remaining = Math.max(0L, Duration.between(now, booking.getLockExpiresAt()).getSeconds());
            }
            return new BookingResponse(
                    booking.getId(),
                    booking.getMatchId(),
                    booking.getSeatId(),
                    booking.getSeatLabel(),
                    booking.getSectionCode(),
                    booking.getCustomerId(),
                    booking.getAmount(),
                    booking.getCurrency(),
                    booking.getStatus(),
                    booking.getLockExpiresAt(),
                    remaining,
                    now,
                    booking.getPaymentReference(),
                    booking.getFailureReason(),
                    booking.getCreatedAt(),
                    booking.getUpdatedAt());
        }
    }
}
