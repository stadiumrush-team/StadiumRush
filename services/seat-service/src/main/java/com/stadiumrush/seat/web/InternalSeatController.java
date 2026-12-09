package com.stadiumrush.seat.web;

import java.time.Instant;
import java.util.UUID;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.stadiumrush.seat.domain.MatchSeat;
import com.stadiumrush.seat.domain.SeatService;
import com.stadiumrush.seat.domain.SeatStatus;

import io.swagger.v3.oas.annotations.Hidden;
import jakarta.validation.constraints.NotNull;

/** Called by Booking Service and Ticket Service through OpenFeign. Not routed by the Gateway. */
@Hidden
@RestController
@RequestMapping("/internal/seats")
class InternalSeatController {

    private final SeatService service;

    InternalSeatController(SeatService service) {
        this.service = service;
    }

    record SeatInfo(Long id, Long matchId, String sectionCode, String rowLabel, int number, String label,
                    SeatStatus status, Instant lockExpiresAt) {
        static SeatInfo of(MatchSeat s) {
            return new SeatInfo(s.getId(), s.getMatchId(), s.getSectionCode(), s.getRowLabel(), s.getNumber(),
                    s.label(), s.getStatus(), s.getLockExpiresAt());
        }
    }

    record LockRequest(@NotNull Long matchId, @NotNull UUID reservationId) {
    }

    record ReservationRef(@NotNull UUID reservationId) {
    }

    @GetMapping("/{id}")
    SeatInfo get(@PathVariable Long id) {
        return SeatInfo.of(service.get(id));
    }

    /** 200 with the lock expiry, or 409 if another reservation holds the seat. */
    @PostMapping("/{id}/lock")
    SeatInfo lock(@PathVariable Long id, @RequestBody LockRequest request) {
        return SeatInfo.of(service.lock(id, request.matchId(), request.reservationId()));
    }

    @PostMapping("/{id}/confirm")
    SeatInfo confirm(@PathVariable Long id, @RequestBody ReservationRef request) {
        return SeatInfo.of(service.confirm(id, request.reservationId()));
    }

    @PostMapping("/{id}/release")
    SeatInfo release(@PathVariable Long id, @RequestBody ReservationRef request) {
        service.release(id, request.reservationId());
        return SeatInfo.of(service.get(id));
    }
}
