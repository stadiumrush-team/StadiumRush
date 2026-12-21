package com.stadiumrush.booking.messaging;

// Noms des topics Kafka utilisés par le Booking Service
public final class BookingTopics {

    // Publié par le Seat Service quand un blocage expire et que la place redevient disponible
    public static final String SEAT_RELEASED = "seat-released";

    // Publiés par le Payment Service (intégration asynchrone optionnelle)
    public static final String PAYMENT_COMPLETED = "payment-completed";
    public static final String PAYMENT_FAILED = "payment-failed";

    // Publiés par le Booking Service pour Ticket Service et Notification Service
    public static final String BOOKING_CONFIRMED = "booking-confirmed";
    public static final String BOOKING_CANCELLED = "booking-cancelled";
    public static final String BOOKING_REFUND_REQUESTED = "booking-refund-requested";

    private BookingTopics() {
    }
}
