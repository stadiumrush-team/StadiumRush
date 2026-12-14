package com.stadiumrush.seat.messaging;

import java.util.List;
import java.util.UUID;

// Contenu JSON des événements échangés sur Kafka
public final class SeatEvents {

    private SeatEvents() {
    }

    // Reçu sur match-created : le match et le plan de son stade
    public record MatchCreated(
            Long matchId,
            List<Section> sections) {

        public record Section(String code, int rowCount, int seatsPerRow) {
        }
    }

    // Publié sur seats-prepared
    public record SeatsPrepared(
            Long matchId,
            int createdSeats) {
    }

    // Publié sur seat-released
    public record SeatReleased(
            Long matchId,
            Long seatId,
            UUID reservationId) {
    }
}
