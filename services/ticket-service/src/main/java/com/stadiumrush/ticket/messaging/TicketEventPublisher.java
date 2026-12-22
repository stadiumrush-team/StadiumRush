package com.stadiumrush.ticket.messaging;

import com.stadiumrush.ticket.domain.Ticket;
import com.stadiumrush.ticket.messaging.TicketEvents.TicketIssued;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

// Publie TicketIssued. Actif seulement si ticket.kafka.enabled=true.
@Component
@ConditionalOnProperty(name = "ticket.kafka.enabled", havingValue = "true")
public class TicketEventPublisher {

    private final KafkaTemplate<String, String> kafka;
    private final JsonMapper json;

    public TicketEventPublisher(KafkaTemplate<String, String> kafka, JsonMapper json) {
        this.kafka = kafka;
        this.json = json;
    }

    public void ticketIssued(Ticket ticket) {
        TicketIssued event = new TicketIssued(
                ticket.getId(),
                ticket.getTicketCode(),
                ticket.getReservationId(),
                ticket.getMatchId(),
                ticket.getSeatId(),
                ticket.getSeatLabel(),
                ticket.getSectionCode(),
                ticket.getUserId(),
                ticket.getQrCode(),
                ticket.getIssuedAt());
        kafka.send(TicketTopics.TICKET_ISSUED, ticket.getReservationId().toString(), json.writeValueAsString(event));
    }
}
