package com.stadiumrush.match.messaging;

import java.util.List;

// Événements échangés par le Match Service
public final class MatchEvents {

    // Même nom de topic que dans SeatTopics du Seat Service
    public static final String MATCH_CREATED = "match-created";

    // Reçu du Seat Service quand les places d'un match sont créées
    public static final String SEATS_PREPARED = "seats-prepared";

    public record SectionInfo(String code, int rowCount, int seatsPerRow) {
    }

    public record MatchCreated(Long matchId, List<SectionInfo> sections) {
    }

    public record SeatsPrepared(Long matchId, int createdSeats) {
    }

    private MatchEvents() {
    }
}