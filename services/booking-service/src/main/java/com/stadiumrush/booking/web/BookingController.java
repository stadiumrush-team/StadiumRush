package com.stadiumrush.booking.web;

import com.stadiumrush.booking.domain.Booking;
import com.stadiumrush.booking.domain.BookingService;
import com.stadiumrush.booking.domain.BookingStatus;
import com.stadiumrush.booking.web.BookingDtos.BookingResponse;
import com.stadiumrush.booking.web.BookingDtos.CreateBookingRequest;
import com.stadiumrush.booking.web.BookingDtos.PayBookingRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/bookings")
public class BookingController {

    private final BookingService bookingService;

    public BookingController(BookingService bookingService) {
        this.bookingService = bookingService;
    }

    // Créer une réservation (bloque la place 5 minutes via seat-service)
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public BookingResponse create(
            @Valid @RequestBody CreateBookingRequest request,
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyHeader,
            @RequestHeader(value = "X-User-Id", required = false) String devUserId,
            Authentication authentication) {
        String key = idempotencyHeader != null && !idempotencyHeader.isBlank()
                ? idempotencyHeader
                : request.idempotencyKey();
        String customerId = resolveCustomerId(authentication, devUserId);
        return BookingResponse.from(bookingService.createBooking(
                request.matchId(), request.seatId(), customerId, key));
    }

    // Lister les réservations du client connecté
    @GetMapping("/me")
    public List<BookingResponse> myBookings(
            @RequestHeader(value = "X-User-Id", required = false) String devUserId,
            Authentication authentication) {
        String customerId = resolveCustomerId(authentication, devUserId);
        return bookingService.listCustomerBookings(customerId).stream()
                .map(BookingResponse::from)
                .toList();
    }

    // Consulter le détail d'une réservation (propriétaire ou ADMIN)
    @GetMapping("/{id}")
    public BookingResponse get(
            @PathVariable UUID id,
            @RequestHeader(value = "X-User-Id", required = false) String devUserId,
            Authentication authentication) {
        return BookingResponse.from(bookingService.getBooking(
                id, resolveCustomerId(authentication, devUserId), isAdmin(authentication)));
    }

    // Lancer le paiement d'une réservation encore valide
    @PostMapping("/{id}/pay")
    public ResponseEntity<BookingResponse> pay(
            @PathVariable UUID id,
            @RequestBody(required = false) PayBookingRequest request,
            @RequestHeader(value = "X-User-Id", required = false) String devUserId,
            Authentication authentication) {
        String scenario = request != null ? request.scenario() : null;
        Booking booking = bookingService.payBooking(
                id, resolveCustomerId(authentication, devUserId), isAdmin(authentication), scenario);
        BookingResponse response = BookingResponse.from(booking);
        if (booking.getStatus() == BookingStatus.PAYMENT_FAILED) {
            return ResponseEntity.status(HttpStatus.PAYMENT_REQUIRED).body(response);
        }
        if (booking.getStatus() == BookingStatus.REFUND_REQUIRED) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body(response);
        }
        return ResponseEntity.ok(response);
    }

    // Annuler une réservation en attente et libérer la place
    @PostMapping("/{id}/cancel")
    public BookingResponse cancel(
            @PathVariable UUID id,
            @RequestHeader(value = "X-User-Id", required = false) String devUserId,
            Authentication authentication) {
        return BookingResponse.from(bookingService.cancelBooking(
                id, resolveCustomerId(authentication, devUserId), isAdmin(authentication)));
    }

    private String resolveCustomerId(Authentication authentication, String devUserId) {
        if (authentication != null && authentication.getName() != null && !authentication.getName().isBlank()) {
            return authentication.getName();
        }
        if (devUserId != null && !devUserId.isBlank()) {
            return devUserId.trim();
        }
        return "anonymous-dev";
    }

    private boolean isAdmin(Authentication authentication) {
        if (authentication == null) {
            return false;
        }
        return authentication.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .anyMatch("ROLE_ADMIN"::equals);
    }
}
