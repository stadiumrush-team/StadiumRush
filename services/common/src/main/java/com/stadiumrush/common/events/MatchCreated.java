package com.stadiumrush.common.events;

import java.util.List;
import java.util.UUID;

/** Published by Match Service when a match is created. Seat Service prepares the seats from the layout. */
public record MatchCreated(UUID eventId, Long matchId, String stadiumName, List<SectionLayout> sections) {

    public record SectionLayout(String code, String category, int rowCount, int seatsPerRow) {
    }
}
