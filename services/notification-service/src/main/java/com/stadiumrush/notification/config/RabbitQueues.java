package com.stadiumrush.notification.config;

import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Declarables;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitQueues {
    public static final String EXCHANGE = "stadiumrush.events";
    public static final String ROUTING_KEY = "ticket.issued";
    public static final String TICKET_QUEUE = "notification.ticket-issued";
    static final String REVIEW_QUEUE = "notification.ticket-issued.review";

    @Bean
    Declarables notificationQueues() {
        var exchange = new TopicExchange(EXCHANGE);
        var tickets = QueueBuilder.durable(TICKET_QUEUE)
                .deadLetterExchange("")
                .deadLetterRoutingKey(REVIEW_QUEUE)
                .build();
        var review = QueueBuilder.durable(REVIEW_QUEUE).build();
        return new Declarables(exchange, tickets, review,
                BindingBuilder.bind(tickets).to(exchange).with(ROUTING_KEY));
    }
}
