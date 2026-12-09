package com.stadiumrush.match.client;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

@FeignClient(name = "booking-service")
public interface BookingClient {

    @GetMapping("/internal/bookings/stats")
    BookingStats stats(@RequestParam Long matchId,
                       @RequestParam(required = false) LocalDateTime from,
                       @RequestParam(required = false) LocalDateTime to);

    record BookingStats(int soldCount, BigDecimal confirmedRevenue, int pendingPayments, int cancelledPayments) {
    }
}
