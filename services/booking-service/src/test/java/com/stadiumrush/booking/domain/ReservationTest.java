package com.stadiumrush.booking.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.Instant;

import org.junit.jupiter.api.Test;

class ReservationTest {

    private Reservation reservation() {
        return new Reservation("client-1", "client@stadiumrush.local", 1L, 5L, new BigDecimal("350"));
    }

    @Test
    void nominalPathEndsConfirmed() {
        Reservation r = reservation();
        r.markLocked(Instant.now().plusSeconds(300));
        r.markPaymentPending();
        r.confirm();
        assertThat(r.getStatus()).isEqualTo(ReservationStatus.CONFIRMED);
        assertThat(r.isFinal()).isTrue();
    }

    @Test
    void aFinalReservationCannotChangeAgain() {
        Reservation r = reservation();
        r.fail();
        assertThatThrownBy(r::confirm).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(r::expire).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void cannotPayBeforeTheSeatIsLocked() {
        assertThatThrownBy(reservation()::markPaymentPending).isInstanceOf(IllegalStateException.class);
    }
}
