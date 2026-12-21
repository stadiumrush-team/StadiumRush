package com.stadiumrush.booking.messaging;

import com.stadiumrush.booking.domain.BookingService;
import com.stadiumrush.booking.messaging.BookingEvents.SeatReleased;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

// Marque automatiquement la réservation comme EXPIRED quand Seat Service libère un blocage expiré.
@Component
@ConditionalOnProperty(name = "booking.kafka.enabled", havingValue = "true")
public class SeatReleasedListener {

    private static final Logger log = LoggerFactory.getLogger(SeatReleasedListener.class);

    private final BookingService bookingService;
    private final JsonMapper json;

    public SeatReleasedListener(BookingService bookingService, JsonMapper json) {
        this.bookingService = bookingService;
        this.json = json;
    }

    @KafkaListener(topics = BookingTopics.SEAT_RELEASED, groupId = "booking-service")
    public void onSeatReleased(String message) {
        SeatReleased event = json.readValue(message, SeatReleased.class);
        if (event.reservationId() == null) {
            return;
        }
        boolean expired = bookingService.markExpiredFromSeatEvent(event.reservationId());
        if (expired) {
            log.info("Réservation {} expirée suite à la libération de la place {}",
                    event.reservationId(), event.seatId());
        } else {
            log.debug("Événement seat-released ignoré pour la réservation {} (déjà traitée)",
                    event.reservationId());
        }
    }
}
