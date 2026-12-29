package com.stadiumrush.booking.web;

import com.stadiumrush.booking.domain.BookingService;
import com.stadiumrush.booking.domain.BookingService.MatchSales;
import com.stadiumrush.booking.domain.BookingStatus;
import com.stadiumrush.booking.web.BookingDtos.BookingPageResponse;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

// Réservé au rôle ADMIN (voir SecurityConfig)
@RestController
@RequestMapping("/bookings/admin")
public class AdminBookingController {

    private static final int MAX_PAGE_SIZE = 100;

    private final BookingService bookingService;

    public AdminBookingController(BookingService bookingService) {
        this.bookingService = bookingService;
    }

    // Réservations, filtrables par match et par état : ?matchId=1&status=CONFIRMED&page=0&size=20
    @GetMapping
    public BookingPageResponse list(
            @RequestParam(required = false) Long matchId,
            @RequestParam(required = false) BookingStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return BookingPageResponse.from(bookingService.searchBookings(
                matchId, status, Math.max(0, page), Math.clamp(size, 1, MAX_PAGE_SIZE)));
    }

    // Ventes par match : recette confirmée et nombre de réservations dans chaque état
    @GetMapping("/sales")
    public List<MatchSales> sales() {
        return bookingService.summarizeSales();
    }
}
