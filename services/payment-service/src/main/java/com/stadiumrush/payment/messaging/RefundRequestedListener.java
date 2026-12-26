package com.stadiumrush.payment.messaging;

import com.stadiumrush.payment.domain.PaymentExceptions.PaymentNotFoundException;
import com.stadiumrush.payment.domain.PaymentService;
import com.stadiumrush.payment.messaging.PaymentEvents.BookingRefundRequested;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

// Rembourse un paiement réussi après l'expiration du blocage (F06, RG09)
@Component
@ConditionalOnProperty(name = "payment.kafka.enabled", havingValue = "true")
public class RefundRequestedListener {

    private static final Logger log = LoggerFactory.getLogger(RefundRequestedListener.class);

    private final PaymentService paymentService;
    private final JsonMapper json;

    public RefundRequestedListener(PaymentService paymentService, JsonMapper json) {
        this.paymentService = paymentService;
        this.json = json;
    }

    @KafkaListener(topics = PaymentTopics.BOOKING_REFUND_REQUESTED, groupId = "payment-service")
    public void onRefundRequested(String message) {
        BookingRefundRequested event = json.readValue(message, BookingRefundRequested.class);
        if (event.reservationId() == null) {
            return;
        }
        try {
            paymentService.refund(event.reservationId(), event.reason());
        } catch (PaymentNotFoundException | IllegalStateException e) {
            // Rien n'a été débité : relire le message n'y changerait rien
            log.warn("Remboursement ignoré pour la réservation {} : {}", event.reservationId(), e.getMessage());
        }
    }
}
