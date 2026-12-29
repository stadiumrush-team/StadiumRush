package com.stadiumrush.booking.web;

import com.stadiumrush.booking.domain.Booking;
import com.stadiumrush.booking.domain.BookingService;
import com.stadiumrush.booking.domain.BookingStatus;
import com.stadiumrush.booking.web.BookingDtos.BookingResponse;
import com.stadiumrush.booking.web.BookingDtos.ConfirmBookingRequest;
import com.stadiumrush.booking.web.BookingDtos.FailBookingRequest;
import io.swagger.v3.oas.annotations.Hidden;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

// Appelé par les autres services (Match, Payment, Ticket). Ces endpoints ne passent pas par le Gateway.
@Hidden
@RestController
@RequestMapping("/internal/bookings")
public class InternalBookingController {

    private final BookingService bookingService;

    public InternalBookingController(BookingService bookingService) {
        this.bookingService = bookingService;
    }

    @GetMapping
    public List<BookingResponse> listByMatch(@RequestParam Long matchId) {
        return bookingService.getInternalBookingsByMatch(matchId).stream()
                .map(BookingResponse::from)
                .toList();
    }

    @GetMapping("/{id}")
    public BookingResponse get(@PathVariable UUID id) {
        return BookingResponse.from(bookingService.getInternalBooking(id));
    }

    @PostMapping("/{id}/confirm")
    public ResponseEntity<BookingResponse> confirm(
            @PathVariable UUID id,
            @RequestBody(required = false) ConfirmBookingRequest request) {
        String ref = request != null ? request.paymentReference() : null;
        Booking booking = bookingService.confirmAfterPayment(id, ref);
        BookingResponse response = BookingResponse.from(booking);
        if (booking.getStatus() == BookingStatus.REFUND_REQUIRED) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body(response);
        }
        return ResponseEntity.ok(response);
    }

    @PostMapping("/{id}/fail")
    public BookingResponse fail(
            @PathVariable UUID id,
            @RequestBody(required = false) FailBookingRequest request) {
        String ref = request != null ? request.paymentReference() : null;
        String reason = request != null ? request.reason() : null;
        return BookingResponse.from(bookingService.handlePaymentFailure(id, ref, reason));
    }
}
