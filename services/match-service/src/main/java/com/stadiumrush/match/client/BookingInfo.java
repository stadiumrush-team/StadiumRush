package com.stadiumrush.match.client;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

// Une réservation reçue du Booking Service.
// On garde seulement les champs utiles pour le rapport de ventes.
public record BookingInfo(
        UUID id,
        Long matchId,
        BigDecimal amount,
        String currency,
        String status,
        LocalDateTime createdAt) {
}