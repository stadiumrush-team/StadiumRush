package com.stadiumrush.ticket.messaging;

import com.stadiumrush.ticket.domain.TicketService;
import com.stadiumrush.ticket.domain.TicketService.IssueCommand;
import com.stadiumrush.ticket.domain.TicketService.IssueResult;
import com.stadiumrush.ticket.messaging.TicketEvents.BookingConfirmed;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

// Crée le billet unique à la confirmation d'achat. Actif si ticket.kafka.enabled=true.
@Component
@ConditionalOnProperty(name = "ticket.kafka.enabled", havingValue = "true")
public class BookingConfirmedListener {

    private static final Logger log = LoggerFactory.getLogger(BookingConfirmedListener.class);

    private final TicketService service;
    private final TicketEventPublisher publisher;
    private final JsonMapper json;

    public BookingConfirmedListener(TicketService service, TicketEventPublisher publisher, JsonMapper json) {
        this.service = service;
        this.publisher = publisher;
        this.json = json;
    }

    @KafkaListener(topics = TicketTopics.BOOKING_CONFIRMED, groupId = "ticket-service")
    public void onBookingConfirmed(String message) {
        BookingConfirmed event = json.readValue(message, BookingConfirmed.class);
        if (service.existsForReservation(event.reservationId())) {
            log.info("Billet déjà émis pour la réservation {}, événement ignoré", event.reservationId());
            return;
        }
        IssueResult result = service.issue(new IssueCommand(
                event.reservationId(),
                event.matchId(),
                event.seatId(),
                event.customerId(),
                event.sectionCode(),
                null,
                null,
                event.seatLabel(),
                null,
                null,
                null,
                null,
                event.amount(),
                event.currency()));
        if (result.created()) {
            publisher.ticketIssued(result.ticket());
            log.info("Billet {} émis pour la réservation {}", result.ticket().getTicketCode(), event.reservationId());
        }
    }
}
