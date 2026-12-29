package com.stadiumrush.match.client;

import java.util.List;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

// Client Feign : appelle le Booking Service trouvé dans Eureka
@FeignClient(name = "booking-service", configuration = InternalApiKeyInterceptor.class)
public interface BookingClient {

    // GET /internal/bookings?matchId=1
    @GetMapping("/internal/bookings")
    List<BookingInfo> getBookingsByMatch(@RequestParam("matchId") Long matchId);
}