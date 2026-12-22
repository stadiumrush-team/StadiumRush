package com.stadiumrush.ticket.messaging;

// Noms des topics Kafka utilisés par le Ticket Service
public final class TicketTopics {

    // Publié par le Booking Service après confirmation de l'achat
    public static final String BOOKING_CONFIRMED = "booking-confirmed";

    // Publié par le Ticket Service une fois le billet unique créé
    public static final String TICKET_ISSUED = "ticket-issued";

    private TicketTopics() {
    }
}
