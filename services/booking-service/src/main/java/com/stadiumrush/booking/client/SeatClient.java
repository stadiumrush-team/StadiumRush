package com.stadiumrush.booking.client;

import java.time.Instant;
import java.util.UUID;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

@FeignClient(name = "seat-service")
public interface SeatClient {

    @GetMapping("/internal/seats/{id}")
    SeatInfo get(@PathVariable Long id);

    @PostMapping("/internal/seats/{id}/lock")
    SeatInfo lock(@PathVariable Long id, @RequestBody LockRequest request);

    @PostMapping("/internal/seats/{id}/confirm")
    SeatInfo confirm(@PathVariable Long id, @RequestBody ReservationRef request);

    @PostMapping("/internal/seats/{id}/release")
    SeatInfo release(@PathVariable Long id, @RequestBody ReservationRef request);

    record SeatInfo(Long id, Long matchId, String sectionCode, String rowLabel, int number, String label,
                    String status, Instant lockExpiresAt) {
    }

    record LockRequest(Long matchId, UUID reservationId) {
    }

    record ReservationRef(UUID reservationId) {
    }
}
