package com.stadiumrush.booking.messaging;

import com.stadiumrush.booking.domain.BookingService;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.util.UUID;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class BookingListenersTest {

    private final JsonMapper json = JsonMapper.builder().build();

    @Test
    void seatReleasedListenerExpiresMatchingBooking() {
        BookingService service = mock(BookingService.class);
        UUID reservationId = UUID.randomUUID();
        when(service.markExpiredFromSeatEvent(reservationId)).thenReturn(true);

        SeatReleasedListener listener = new SeatReleasedListener(service, json);
        listener.onSeatReleased("""
                {"matchId":1,"seatId":10,"reservationId":"%s"}
                """.formatted(reservationId));

        verify(service).markExpiredFromSeatEvent(reservationId);
    }

    @Test
    void paymentResultListenerDelegatesCompletedAndFailedEvents() {
        BookingService service = mock(BookingService.class);
        UUID res1 = UUID.randomUUID();
        UUID res2 = UUID.randomUUID();

        PaymentResultListener listener = new PaymentResultListener(service, json);
        listener.onPaymentCompleted("""
                {"reservationId":"%s","paymentReference":"PAY-1","amount":35.00,"currency":"EUR"}
                """.formatted(res1));
        listener.onPaymentFailed("""
                {"reservationId":"%s","paymentReference":"PAY-2","reason":"Carte expirée"}
                """.formatted(res2));

        verify(service).confirmAfterPaymentEvent(res1, "PAY-1", new BigDecimal("35.00"), "EUR");
        verify(service).handlePaymentFailure(res2, "PAY-2", "Carte expirée");
    }
}
