package com.stadiumrush.notification.messaging;

import com.stadiumrush.notification.config.RabbitQueues;
import com.stadiumrush.notification.model.TicketIssued;
import com.stadiumrush.notification.service.NotificationService;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

@Component
public class TicketListener {
    private final JsonMapper json = JsonMapper.builder().build();
    private final NotificationService notifications;

    public TicketListener(NotificationService notifications) {
        this.notifications = notifications;
    }

    @RabbitListener(queues = RabbitQueues.TICKET_QUEUE)
    public void onTicketIssued(Message message) {
        TicketIssued ticket = json.readValue(message.getBody(), TicketIssued.class);
        if (ticket == null || !ticket.isValid()) {
            throw new AmqpRejectAndDontRequeueException("Missing or invalid ticket number or user ID");
        }
        notifications.register(ticket);
    }
}
