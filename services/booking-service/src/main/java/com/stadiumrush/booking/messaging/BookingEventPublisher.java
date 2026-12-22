package com.stadiumrush.booking.messaging;

import com.stadiumrush.booking.domain.Booking;
import com.stadiumrush.booking.messaging.BookingEvents.BookingCancelled;
import com.stadiumrush.booking.messaging.BookingEvents.BookingConfirmed;
import com.stadiumrush.booking.messaging.BookingEvents.BookingRefundRequested;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

import java.time.LocalDateTime;

// Publie les événements de réservation sur Kafka. Actif seulement si booking.kafka.enabled=true.
@Component
@ConditionalOnProperty(name = "booking.kafka.enabled", havingValue = "true")
public class BookingEventPublisher {

    private final KafkaTemplate<String, String> kafka;
    private final JsonMapper json;

    public BookingEventPublisher(KafkaTemplate<String, String> kafka, JsonMapper json) {
        this.kafka = kafka;
        this.json = json;
    }

    public void bookingConfirmed(Booking booking) {
        send(BookingTopics.BOOKING_CONFIRMED, booking.getId().toString(),
                new BookingConfirmed(
                        booking.getId(),
                        booking.getMatchId(),
                        booking.getSeatId(),
                        booking.getSeatLabel(),
                        booking.getSectionCode(),
                        booking.getCustomerId(),
                        booking.getAmount(),
                        booking.getCurrency(),
                        booking.getPaymentReference(),
                        LocalDateTime.now()));
    }

    public void bookingCancelled(Booking booking, String reason) {
        send(BookingTopics.BOOKING_CANCELLED, booking.getId().toString(),
                new BookingCancelled(
                        booking.getId(),
                        booking.getMatchId(),
                        booking.getSeatId(),
                        booking.getCustomerId(),
                        reason,
                        booking.getStatus()));
    }

    public void refundRequested(Booking booking, String reason) {
        send(BookingTopics.BOOKING_REFUND_REQUESTED, booking.getId().toString(),
                new BookingRefundRequested(
                        booking.getId(),
                        booking.getMatchId(),
                        booking.getSeatId(),
                        booking.getCustomerId(),
                        booking.getPaymentReference(),
                        booking.getAmount(),
                        booking.getCurrency(),
                        reason));
    }

    private void send(String topic, String key, Object event) {
        kafka.send(topic, key, json.writeValueAsString(event));
    }
}
