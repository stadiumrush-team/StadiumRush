package com.stadiumrush.payment.messaging;

// Noms des topics Kafka utilisés par le Payment Service
public final class PaymentTopics {

    // Publiés par le Payment Service, consommés par le Booking Service
    public static final String PAYMENT_COMPLETED = "payment-completed";
    public static final String PAYMENT_FAILED = "payment-failed";

    // Publié par le Booking Service quand un paiement réussit après l'expiration du blocage
    public static final String BOOKING_REFUND_REQUESTED = "booking-refund-requested";

    private PaymentTopics() {
    }
}
