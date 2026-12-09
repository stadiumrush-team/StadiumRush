package com.stadiumrush.seat.domain;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.stadiumrush.common.events.MatchCreated;
import com.stadiumrush.common.web.NotFoundException;

@Service
@Transactional
public class SeatService {

    private final MatchSeatRepository seats;
    private final Duration lockDuration;

    SeatService(MatchSeatRepository seats, @Value("${stadiumrush.seat-lock.duration:5m}") Duration lockDuration) {
        this.seats = seats;
        this.lockDuration = lockDuration;
    }

    @Transactional(readOnly = true)
    public List<MatchSeat> plan(Long matchId) {
        return seats.findByMatchIdOrderBySectionCodeAscRowLabelAscNumberAsc(matchId);
    }

    @Transactional(readOnly = true)
    public MatchSeat get(Long seatId) {
        return seats.findById(seatId).orElseThrow(() -> new NotFoundException("Place introuvable : " + seatId));
    }

    @Transactional(readOnly = true)
    public List<Object[]> occupancy(Long matchId) {
        return seats.countBySectionAndStatus(matchId);
    }

    /** Creates the seats of a match from its stadium layout. Returns 0 if they already exist. */
    public int prepare(MatchCreated layout) {
        if (seats.countByMatchId(layout.matchId()) > 0) {
            return 0;
        }
        List<MatchSeat> created = new ArrayList<>();
        for (MatchCreated.SectionLayout section : layout.sections()) {
            for (int row = 0; row < section.rowCount(); row++) {
                String rowLabel = String.valueOf((char) ('A' + row));
                for (int n = 1; n <= section.seatsPerRow(); n++) {
                    created.add(new MatchSeat(layout.matchId(), section.code(), rowLabel, n));
                }
            }
        }
        seats.saveAll(created);
        return created.size();
    }

    public MatchSeat lock(Long seatId, Long matchId, UUID reservationId) {
        MatchSeat seat = get(seatId);
        if (!seat.getMatchId().equals(matchId)) {
            throw new IllegalArgumentException("La place n'appartient pas à ce match");
        }
        seat.lock(reservationId, Instant.now(), lockDuration);
        // Flush now so that a concurrent lock fails here with an optimistic locking error (409).
        return seats.saveAndFlush(seat);
    }

    public MatchSeat confirm(Long seatId, UUID reservationId) {
        MatchSeat seat = get(seatId);
        seat.confirm(reservationId, Instant.now());
        return seats.saveAndFlush(seat);
    }

    public boolean release(Long seatId, UUID reservationId) {
        return get(seatId).release(reservationId);
    }

    /** RG05: LOCKED seats whose lock has expired become AVAILABLE. Returns the released seats with their former holder. */
    public List<ReleasedSeat> releaseExpired() {
        List<ReleasedSeat> released = new ArrayList<>();
        for (MatchSeat seat : seats.findByStatusAndLockExpiresAtBefore(SeatStatus.LOCKED, Instant.now())) {
            UUID holder = seat.getLockedByReservationId();
            if (seat.release(holder)) {
                released.add(new ReleasedSeat(seat.getMatchId(), seat.getId(), holder));
            }
        }
        return released;
    }

    public record ReleasedSeat(Long matchId, Long seatId, UUID reservationId) {
    }
}
