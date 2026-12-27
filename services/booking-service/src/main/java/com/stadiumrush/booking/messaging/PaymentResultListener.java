package com.stadiumrush.booking.messaging;

import com.stadiumrush.booking.domain.BookingExceptions.BookingConflictException;
import com.stadiumrush.booking.domain.BookingService;
import com.stadiumrush.booking.messaging.BookingEvents.PaymentCompleted;
import com.stadiumrush.booking.messaging.BookingEvents.PaymentFailed;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

// Écoute les résultats de paiement asynchrones (si Payment Service publie sur Kafka)
@Component
@ConditionalOnProperty(name = "booking.kafka.enabled", havingValue = "true")
public class PaymentResultListener {

    private static final Logger log = LoggerFactory.getLogger(PaymentResultListener.class);

    private final BookingService bookingService;
    private final JsonMapper json;

    public PaymentResultListener(BookingService bookingService, JsonMapper json) {
        this.bookingService = bookingService;
        this.json = json;
    }

    @KafkaListener(topics = BookingTopics.PAYMENT_COMPLETED, groupId = "booking-service")
    public void onPaymentCompleted(String message) {
        PaymentCompleted event = json.readValue(message, PaymentCompleted.class);
        if (event.reservationId() == null) {
            return;
        }
        try {
            bookingService.confirmAfterPaymentEvent(
                    event.reservationId(), event.paymentReference(), event.amount(), event.currency());
            log.info("Réservation {} confirmée après événement payment-completed", event.reservationId());
        } catch (BookingConflictException e) {
            // Cas F06 déjà enregistré en REFUND_REQUIRED ou réservation non confirmable
            log.warn("Confirmation impossible pour la réservation {} après payment-completed : {}",
                    event.reservationId(), e.getMessage());
        }
    }

    @KafkaListener(topics = BookingTopics.PAYMENT_FAILED, groupId = "booking-service")
    public void onPaymentFailed(String message) {
        PaymentFailed event = json.readValue(message, PaymentFailed.class);
        if (event.reservationId() == null) {
            return;
        }
        bookingService.handlePaymentFailure(event.reservationId(), event.paymentReference(), event.reason());
        log.info("Échec de paiement traité pour la réservation {}", event.reservationId());
    }
}
