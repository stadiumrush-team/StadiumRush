package com.stadiumrush.booking.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

import java.time.LocalDateTime;
import java.util.UUID;

// Client OpenFeign vers les endpoints internes du Seat Service (/internal/seats)
@FeignClient(name = "seat-service", url = "${booking.seat-service.url:}",
        configuration = InternalApiKeyInterceptor.class)
public interface SeatServiceClient {

    @GetMapping("/internal/seats/{seatId}")
    SeatDetailResponse getSeat(@PathVariable("seatId") Long seatId);

    @PostMapping("/internal/seats/{seatId}/lock")
    SeatDetailResponse lockSeat(@PathVariable("seatId") Long seatId, @RequestBody LockSeatRequest request);

    @PostMapping("/internal/seats/{seatId}/confirm")
    SeatDetailResponse confirmSeat(@PathVariable("seatId") Long seatId, @RequestBody ReservationRequest request);

    @PostMapping("/internal/seats/{seatId}/release")
    SeatDetailResponse releaseSeat(@PathVariable("seatId") Long seatId, @RequestBody ReservationRequest request);

    record LockSeatRequest(Long matchId, UUID reservationId) {
    }

    record ReservationRequest(UUID reservationId) {
    }

    record SeatDetailResponse(
            Long id,
            Long matchId,
            String sectionCode,
            String rowLabel,
            int seatNumber,
            String label,
            String status,
            UUID reservationId,
            LocalDateTime lockExpiresAt) {
    }
}
