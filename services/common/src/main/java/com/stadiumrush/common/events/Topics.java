package com.stadiumrush.common.events;

/** Kafka topic names. One topic per event type. */
public final class Topics {
    public static final String MATCH_CREATED = "match.created";
    public static final String SEATS_PREPARED = "seat.prepared";
    public static final String SEAT_RELEASED = "seat.released";
    public static final String PAYMENT_SUCCEEDED = "payment.succeeded";
    public static final String PAYMENT_REFUSED = "payment.refused";
    public static final String BOOKING_CONFIRMED = "booking.confirmed";
    public static final String REFUND_REQUESTED = "booking.refund-requested";
    public static final String TICKET_ISSUED = "ticket.issued";

    private Topics() {
    }
}
