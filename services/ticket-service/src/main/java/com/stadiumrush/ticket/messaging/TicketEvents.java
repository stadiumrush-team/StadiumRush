package com.stadiumrush.ticket.messaging;

import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.stadiumrush.common.events.BookingConfirmed;
import com.stadiumrush.common.events.Topics;
import com.stadiumrush.ticket.domain.ProcessedEventRepository;
import com.stadiumrush.ticket.domain.TicketService;

@Component
class TicketEvents {

    private final TicketService tickets;
    private final ProcessedEventRepository processed;

    TicketEvents(TicketService tickets, ProcessedEventRepository processed) {
        this.tickets = tickets;
        this.processed = processed;
    }

    @KafkaListener(topics = Topics.BOOKING_CONFIRMED)
    @Transactional
    void onBookingConfirmed(BookingConfirmed event) {
        if (processed.markProcessed(event.eventId(), "ticket-service")) {
            tickets.issue(event);
        }
    }

    @Configuration
    static class TopicConfig {
        @Bean
        NewTopic ticketIssuedTopic() {
            return TopicBuilder.name(Topics.TICKET_ISSUED).partitions(1).replicas(1).build();
        }
    }
}
