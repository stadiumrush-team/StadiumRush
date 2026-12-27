package com.stadiumrush.ticket.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

import java.math.BigDecimal;
import java.util.UUID;

// Client OpenFeign vers le Booking Service pour vérifier la réservation avant d'émettre un billet
@FeignClient(name = "booking-service", url = "${ticket.booking-service.url:}",
        configuration = InternalApiKeyInterceptor.class)
public interface BookingServiceClient {

    @GetMapping("/internal/bookings/{id}")
    BookingResponse getBooking(@PathVariable("id") UUID id);

    record BookingResponse(
            UUID id,
            Long matchId,
            Long seatId,
            String seatLabel,
            String sectionCode,
            String customerId,
            BigDecimal amount,
            String currency,
            String status) {
    }
}
