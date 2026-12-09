package com.stadiumrush.booking.domain;

import java.util.UUID;

import org.springframework.stereotype.Component;

import com.stadiumrush.common.events.BookingConfirmed;
import com.stadiumrush.common.events.RefundRequested;

import tools.jackson.databind.json.JsonMapper;

/** Writes events to the outbox, in the caller's transaction. */
@Component
public class BookingEventFactory {

    private final BookingOutboxRepository outbox;
    private final JsonMapper json;

    BookingEventFactory(BookingOutboxRepository outbox, JsonMapper json) {
        this.outbox = outbox;
        this.json = json;
    }

    public void bookingConfirmed(Reservation r) {
        UUID eventId = UUID.randomUUID();
        save(eventId, r, new BookingConfirmed(eventId, r.getId(), r.getClientId(), r.getClientEmail(),
                r.getMatchId(), r.getSeatId(), r.getAmount()));
    }

    public void refundRequested(Reservation r, String reason) {
        UUID eventId = UUID.randomUUID();
        save(eventId, r, new RefundRequested(eventId, r.getId(), r.getPaymentId(), reason));
    }

    private void save(UUID eventId, Reservation r, Object event) {
        outbox.save(new BookingOutboxEvent(eventId, r.getId(), event.getClass().getSimpleName(),
                json.writeValueAsString(event)));
    }
}
