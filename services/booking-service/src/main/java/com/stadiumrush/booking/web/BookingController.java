package com.stadiumrush.booking.web;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.stadiumrush.booking.domain.BookingService;
import com.stadiumrush.booking.domain.Reservation;
import com.stadiumrush.booking.domain.ReservationStatus;
import com.stadiumrush.common.security.CurrentUser;

import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

@RestController
@RequestMapping("/bookings")
class BookingController {

    private final BookingService service;

    BookingController(BookingService service) {
        this.service = service;
    }

    record CreateBookingRequest(@NotNull Long matchId, @NotNull Long seatId) {
    }

    record ReservationView(UUID id, Long matchId, Long seatId, BigDecimal amount, ReservationStatus status,
                           Instant expiresAt, long secondsLeft, UUID paymentId, Instant createdAt) {
        static ReservationView of(Reservation r) {
            long left = r.getStatus() == ReservationStatus.LOCKED && r.getExpiresAt() != null
                    ? Math.max(0, r.getExpiresAt().getEpochSecond() - Instant.now().getEpochSecond()) : 0;
            return new ReservationView(r.getId(), r.getMatchId(), r.getSeatId(), r.getAmount(), r.getStatus(),
                    r.getExpiresAt(), left, r.getPaymentId(), r.getCreatedAt());
        }
    }

    record PayView(ReservationView reservation, String paymentStatus, String message) {
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('CLIENT')")
    @Operation(summary = "Réserver une place : la place est bloquée 5 minutes (409 si elle vient d'être prise)")
    ReservationView create(@Valid @RequestBody CreateBookingRequest request, @AuthenticationPrincipal Jwt jwt) {
        return ReservationView.of(service.reserve(CurrentUser.from(jwt), request.matchId(), request.seatId()));
    }

    @PostMapping("/{id}/pay")
    @PreAuthorize("hasRole('CLIENT')")
    @Operation(summary = "Payer une réservation bloquée. 202 si le paiement est accepté ou à vérifier")
    ResponseEntity<PayView> pay(@PathVariable UUID id, @AuthenticationPrincipal Jwt jwt) {
        BookingService.PayOutcome outcome = service.pay(CurrentUser.from(jwt), id);
        PayView body = new PayView(ReservationView.of(outcome.reservation()), outcome.paymentStatus(), outcome.message());
        HttpStatus status = "REFUSED".equals(outcome.paymentStatus()) ? HttpStatus.OK : HttpStatus.ACCEPTED;
        return ResponseEntity.status(status).body(body);
    }

    @GetMapping("/me")
    @Operation(summary = "Mes réservations")
    List<ReservationView> mine(@AuthenticationPrincipal Jwt jwt) {
        return service.mine(CurrentUser.from(jwt)).stream().map(ReservationView::of).toList();
    }

    @GetMapping("/{id}")
    @Operation(summary = "Détail d'une réservation (la sienne, ou toutes pour un administrateur)")
    ReservationView get(@PathVariable UUID id, @AuthenticationPrincipal Jwt jwt) {
        return ReservationView.of(service.getFor(CurrentUser.from(jwt), id));
    }

    @GetMapping
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Réservations par match, filtrables par état")
    List<ReservationView> search(@RequestParam(required = false) Long matchId,
                                 @RequestParam(required = false) ReservationStatus status) {
        return service.search(matchId, status).stream().map(ReservationView::of).toList();
    }

    @GetMapping("/stats")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Ventes confirmées et montants d'un match")
    BookingService.SalesStats stats(@RequestParam Long matchId) {
        return service.stats(matchId, null, null);
    }
}
