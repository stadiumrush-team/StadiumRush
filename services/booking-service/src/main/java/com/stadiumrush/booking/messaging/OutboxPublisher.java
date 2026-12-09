package com.stadiumrush.booking.messaging;

import java.util.Map;
import java.util.concurrent.TimeUnit;

import org.apache.kafka.clients.admin.NewTopic;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.stadiumrush.booking.domain.BookingOutboxEvent;
import com.stadiumrush.booking.domain.BookingOutboxRepository;
import com.stadiumrush.common.events.BookingConfirmed;
import com.stadiumrush.common.events.RefundRequested;
import com.stadiumrush.common.events.Topics;

import tools.jackson.databind.json.JsonMapper;

/** Sends outbox events to Kafka, oldest first. An event stays in the outbox until Kafka acknowledges it. */
@Component
class OutboxPublisher {

    private static final Logger log = LoggerFactory.getLogger(OutboxPublisher.class);

    private record Route(String topic, Class<?> type) {
    }

    private static final Map<String, Route> ROUTES = Map.of(
            BookingConfirmed.class.getSimpleName(), new Route(Topics.BOOKING_CONFIRMED, BookingConfirmed.class),
            RefundRequested.class.getSimpleName(), new Route(Topics.REFUND_REQUESTED, RefundRequested.class));

    private final BookingOutboxRepository outbox;
    private final KafkaTemplate<String, Object> kafka;
    private final JsonMapper json;

    OutboxPublisher(BookingOutboxRepository outbox, KafkaTemplate<String, Object> kafka, JsonMapper json) {
        this.outbox = outbox;
        this.kafka = kafka;
        this.json = json;
    }

    @Scheduled(fixedDelayString = "${stadiumrush.outbox.publish-interval:2s}")
    @Transactional
    public void publish() {
        for (BookingOutboxEvent event : outbox.findTop100ByPublishedAtIsNullOrderByCreatedAt()) {
            Route route = ROUTES.get(event.getEventType());
            try {
                Object payload = json.readValue(event.getPayload(), route.type());
                kafka.send(route.topic(), event.getAggregateId().toString(), payload).get(10, TimeUnit.SECONDS);
                event.markPublished();
            } catch (Exception e) {
                log.warn("Événement {} non publié, nouvel essai plus tard : {}", event.getId(), e.getMessage());
                return;
            }
        }
    }

    @Configuration
    static class TopicConfig {
        @Bean
        NewTopic bookingConfirmedTopic() {
            return TopicBuilder.name(Topics.BOOKING_CONFIRMED).partitions(1).replicas(1).build();
        }

        @Bean
        NewTopic refundRequestedTopic() {
            return TopicBuilder.name(Topics.REFUND_REQUESTED).partitions(1).replicas(1).build();
        }
    }
}
