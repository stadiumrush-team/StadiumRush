package com.stadiumrush.booking.web;

import java.time.LocalDateTime;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.stadiumrush.booking.domain.BookingService;

import io.swagger.v3.oas.annotations.Hidden;

@Hidden
@RestController
@RequestMapping("/internal/bookings")
class InternalBookingController {

    private final BookingService service;

    InternalBookingController(BookingService service) {
        this.service = service;
    }

    @GetMapping("/stats")
    BookingService.SalesStats stats(@RequestParam Long matchId,
                                    @RequestParam(required = false) LocalDateTime from,
                                    @RequestParam(required = false) LocalDateTime to) {
        return service.stats(matchId, from, to);
    }
}
