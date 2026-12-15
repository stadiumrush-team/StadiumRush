package com.stadiumrush.match.messaging;

import java.util.List;

// Événements publiés par le Match Service
public final class MatchEvents {

    // Même nom de topic que dans SeatTopics du Seat Service
    public static final String MATCH_CREATED = "match-created";

    public record SectionInfo(String code, int rowCount, int seatsPerRow) {
    }

    public record MatchCreated(Long matchId, List<SectionInfo> sections) {
    }

    private MatchEvents() {
    }
}