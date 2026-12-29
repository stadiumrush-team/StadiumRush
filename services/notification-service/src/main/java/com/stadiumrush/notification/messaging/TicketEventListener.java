package com.stadiumrush.notification.messaging;

import com.stadiumrush.notification.model.TicketIssued;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

@Component
@ConditionalOnProperty(name = "notification.kafka-enabled", havingValue = "true")
public class TicketEventListener {
    private static final Logger log = LoggerFactory.getLogger(TicketEventListener.class);
    private final JsonMapper json = JsonMapper.builder().build();
    private final TicketPublisher publisher;

    public TicketEventListener(TicketPublisher publisher) {
        this.publisher = publisher;
    }

    @KafkaListener(topics = "ticket-issued", groupId = "stadiumrush-notifications")
    public void receive(String body) {
        var event = json.readTree(body);
        var ticket = new TicketIssued(event.path("customerId").asString(""),
                event.path("ticketCode").asString(""));
        if (!ticket.isValid()) {
            log.warn("Ignoring a ticket event without a valid buyer or ticket code");
            return;
        }
        publisher.publish(ticket);
    }
}
