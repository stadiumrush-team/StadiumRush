package com.stadiumrush.booking.messaging;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import com.stadiumrush.booking.domain.BookingService;
import com.stadiumrush.booking.domain.ProcessedEventRepository;
import com.stadiumrush.common.events.PaymentRefused;
import com.stadiumrush.common.events.PaymentSucceeded;
import com.stadiumrush.common.events.SeatReleased;
import com.stadiumrush.common.events.Topics;

/** Each event is handled once: the event id is stored in the same transaction as its effect. */
@Component
class BookingListeners {

    private static final Logger log = LoggerFactory.getLogger(BookingListeners.class);
    private static final String CONSUMER = "booking-service";

    private final BookingService bookings;
    private final ProcessedEventRepository processed;
    private final TransactionTemplate tx;

    BookingListeners(BookingService bookings, ProcessedEventRepository processed, TransactionTemplate tx) {
        this.bookings = bookings;
        this.processed = processed;
        this.tx = tx;
    }

    @KafkaListener(topics = Topics.PAYMENT_SUCCEEDED)
    void onPaymentSucceeded(PaymentSucceeded event) {
        tx.executeWithoutResult(status -> {
            if (processed.markProcessed(event.eventId(), CONSUMER)) {
                bookings.onPaymentSucceeded(event.reservationId(), event.paymentId());
            }
        });
    }

    @KafkaListener(topics = Topics.PAYMENT_REFUSED)
    void onPaymentRefused(PaymentRefused event) {
        tx.executeWithoutResult(status -> {
            if (processed.markProcessed(event.eventId(), CONSUMER)) {
                bookings.onPaymentRefused(event.reservationId());
            }
        });
    }

    @KafkaListener(topics = Topics.SEAT_RELEASED)
    void onSeatReleased(SeatReleased event) {
        tx.executeWithoutResult(status -> {
            if (processed.markProcessed(event.eventId(), CONSUMER)) {
                bookings.onSeatReleased(event.reservationId());
            }
        });
    }

    @Scheduled(fixedDelayString = "${stadiumrush.expiry.check-interval:15s}")
    void expireOverdue() {
        int expired = bookings.expireOverdue();
        if (expired > 0) {
            log.info("{} réservation(s) expirée(s)", expired);
        }
    }
}
