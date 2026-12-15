package com.stadiumrush.seat.messaging;

// Noms des topics Kafka utilisés par le Seat Service
public final class SeatTopics {

    // Publié par le Match Service quand un match est créé
    public static final String MATCH_CREATED = "match-created";

    // Publié par le Seat Service quand les places d'un match sont prêtes
    public static final String SEATS_PREPARED = "seats-prepared";

    // Publié par le Seat Service quand un blocage expire et que la place redevient disponible
    public static final String SEAT_RELEASED = "seat-released";

    private SeatTopics() {
    }
}
