package com.stadiumrush.seat.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import com.stadiumrush.common.web.ConflictException;

class MatchSeatTest {

    private static final Duration FIVE_MINUTES = Duration.ofMinutes(5);
    private final Instant now = Instant.parse("2026-12-09T10:00:00Z");
    private final UUID r1 = UUID.randomUUID();
    private final UUID r2 = UUID.randomUUID();

    @Test
    void locksAnAvailableSeatForFiveMinutes() {
        MatchSeat seat = new MatchSeat(1L, "A", "B", 12);
        seat.lock(r1, now, FIVE_MINUTES);
        assertThat(seat.getStatus()).isEqualTo(SeatStatus.LOCKED);
        assertThat(seat.getLockExpiresAt()).isEqualTo(now.plus(FIVE_MINUTES));
    }

    @Test
    void refusesASeatLockedByAnotherReservation() {
        MatchSeat seat = new MatchSeat(1L, "A", "B", 12);
        seat.lock(r1, now, FIVE_MINUTES);
        assertThatThrownBy(() -> seat.lock(r2, now.plusSeconds(60), FIVE_MINUTES))
                .isInstanceOf(ConflictException.class);
    }

    @Test
    void anExpiredLockCanBeTakenByAnotherReservation() {
        MatchSeat seat = new MatchSeat(1L, "A", "B", 12);
        seat.lock(r1, now, FIVE_MINUTES);
        seat.lock(r2, now.plus(Duration.ofMinutes(6)), FIVE_MINUTES);
        assertThat(seat.getLockedByReservationId()).isEqualTo(r2);
    }

    @Test
    void onlyTheHolderOfAValidLockCanBuy() {
        MatchSeat seat = new MatchSeat(1L, "A", "B", 12);
        seat.lock(r1, now, FIVE_MINUTES);
        assertThatThrownBy(() -> seat.confirm(r2, now)).isInstanceOf(ConflictException.class);
        assertThatThrownBy(() -> seat.confirm(r1, now.plus(Duration.ofMinutes(6))))
                .isInstanceOf(ConflictException.class);
        seat.confirm(r1, now.plusSeconds(60));
        assertThat(seat.getStatus()).isEqualTo(SeatStatus.SOLD);
    }

    @Test
    void releaseIgnoresAnotherReservation() {
        MatchSeat seat = new MatchSeat(1L, "A", "B", 12);
        seat.lock(r1, now, FIVE_MINUTES);
        assertThat(seat.release(r2)).isFalse();
        assertThat(seat.release(r1)).isTrue();
        assertThat(seat.getStatus()).isEqualTo(SeatStatus.AVAILABLE);
    }
}
