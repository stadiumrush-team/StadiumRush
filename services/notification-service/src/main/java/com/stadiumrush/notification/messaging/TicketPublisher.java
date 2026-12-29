package com.stadiumrush.notification.messaging;

import com.stadiumrush.notification.config.RabbitQueues;
import com.stadiumrush.notification.model.TicketIssued;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

@Component
public class TicketPublisher {
    private final RabbitTemplate rabbit;
    private final JsonMapper json = JsonMapper.builder().build();

    public TicketPublisher(RabbitTemplate rabbit) {
        this.rabbit = rabbit;
    }

    public void publish(TicketIssued ticket) {
        String body = json.writeValueAsString(ticket);
        rabbit.convertAndSend(RabbitQueues.EXCHANGE, RabbitQueues.ROUTING_KEY, body);
    }
}
