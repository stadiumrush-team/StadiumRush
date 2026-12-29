package com.stadiumrush.booking.web;

import com.stadiumrush.booking.domain.Booking;
import com.stadiumrush.booking.domain.BookingService;
import com.stadiumrush.booking.domain.BookingStatus;
import com.stadiumrush.booking.web.BookingDtos.BookingResponse;
import com.stadiumrush.booking.web.BookingDtos.CreateBookingRequest;
import com.stadiumrush.booking.web.BookingDtos.PayBookingRequest;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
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

@Tag(name = "Réservations")
@RestController
@RequestMapping("/bookings")
public class BookingController {

    private final BookingService bookingService;

    public BookingController(BookingService bookingService) {
        this.bookingService = bookingService;
    }

    @Operation(summary = "Réserver une place, bloquée 5 minutes",
            description = "Rôle CLIENT. Le montant est fixé par le serveur.")
    @ApiResponse(responseCode = "201", description = "Place bloquée 5 minutes")
    @ApiResponse(responseCode = "409", description = "Place déjà prise ou ventes fermées")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public BookingResponse create(
            @Valid @RequestBody CreateBookingRequest request,
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyHeader,
            @Parameter(hidden = true) @RequestHeader(value = "X-User-Id", required = false) String devUserId,
            Authentication authentication) {
        String key = idempotencyHeader != null && !idempotencyHeader.isBlank()
                ? idempotencyHeader
                : request.idempotencyKey();
        String customerId = resolveCustomerId(authentication, devUserId);
        return BookingResponse.from(bookingService.createBooking(
                request.matchId(), request.seatId(), customerId, key));
    }

    @Operation(summary = "Lister les réservations du client connecté")
    @GetMapping("/me")
    public List<BookingResponse> myBookings(
            @Parameter(hidden = true) @RequestHeader(value = "X-User-Id", required = false) String devUserId,
            Authentication authentication) {
        String customerId = resolveCustomerId(authentication, devUserId);
        return bookingService.listCustomerBookings(customerId).stream()
                .map(BookingResponse::from)
                .toList();
    }

    @Operation(summary = "Consulter le détail d'une réservation", description = "Le propriétaire ou le rôle ADMIN.")
    @GetMapping("/{id}")
    public BookingResponse get(
            @PathVariable UUID id,
            @Parameter(hidden = true) @RequestHeader(value = "X-User-Id", required = false) String devUserId,
            Authentication authentication) {
        return BookingResponse.from(bookingService.getBooking(
                id, resolveCustomerId(authentication, devUserId), isAdmin(authentication)));
    }

    @Operation(summary = "Payer une réservation encore valide",
            description = "Rôle CLIENT. Scénarios de test : SUCCESS, REFUSED, SLOW, FAILURE.")
    @ApiResponse(responseCode = "200", description = "Réservation confirmée")
    @ApiResponse(responseCode = "402", description = "Paiement refusé, place libérée")
    @ApiResponse(responseCode = "409", description = "La réservation ne peut plus être payée")
    @ApiResponse(responseCode = "503", description = "Paiement trop lent ou en panne : à vérifier ou à réessayer")
    @PostMapping("/{id}/pay")
    public ResponseEntity<BookingResponse> pay(
            @PathVariable UUID id,
            @RequestBody(required = false) PayBookingRequest request,
            @Parameter(hidden = true) @RequestHeader(value = "X-User-Id", required = false) String devUserId,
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

    @Operation(summary = "Annuler une réservation en attente et libérer la place",
            description = "Le propriétaire ou le rôle ADMIN.")
    @PostMapping("/{id}/cancel")
    public BookingResponse cancel(
            @PathVariable UUID id,
            @Parameter(hidden = true) @RequestHeader(value = "X-User-Id", required = false) String devUserId,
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
