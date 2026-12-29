package com.stadiumrush.booking.web;

import com.stadiumrush.booking.domain.BookingService;
import com.stadiumrush.booking.domain.BookingService.MatchSales;
import com.stadiumrush.booking.domain.BookingStatus;
import com.stadiumrush.booking.web.BookingDtos.BookingPageResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

// Réservé au rôle ADMIN (voir SecurityConfig)
@Tag(name = "Suivi des réservations")
@RestController
@RequestMapping("/bookings/admin")
public class AdminBookingController {

    private static final int MAX_PAGE_SIZE = 100;

    private final BookingService bookingService;

    public AdminBookingController(BookingService bookingService) {
        this.bookingService = bookingService;
    }

    @Operation(summary = "Rechercher des réservations par match et par état",
            description = "Rôle ADMIN. 100 réservations par page au maximum.")
    @GetMapping
    public BookingPageResponse list(
            @RequestParam(required = false) Long matchId,
            @RequestParam(required = false) BookingStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return BookingPageResponse.from(bookingService.searchBookings(
                matchId, status, Math.max(0, page), Math.clamp(size, 1, MAX_PAGE_SIZE)));
    }

    @Operation(summary = "Ventes par match : recette confirmée et nombre de réservations dans chaque état",
            description = "Rôle ADMIN.")
    @GetMapping("/sales")
    public List<MatchSales> sales() {
        return bookingService.summarizeSales();
    }
}
