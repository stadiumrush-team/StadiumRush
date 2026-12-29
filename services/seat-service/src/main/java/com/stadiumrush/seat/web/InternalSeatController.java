package com.stadiumrush.seat.web;

import com.stadiumrush.seat.domain.SeatService;
import com.stadiumrush.seat.web.SeatDtos.LockSeatRequest;
import com.stadiumrush.seat.web.SeatDtos.ReservationRequest;
import com.stadiumrush.seat.web.SeatDtos.SeatDetailResponse;
import io.swagger.v3.oas.annotations.Hidden;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

// Appelé par les autres services (Booking, Ticket). Ces endpoints ne passent pas par le Gateway.
@Hidden
@RestController
@RequestMapping("/internal/seats")
public class InternalSeatController {

    private final SeatService service;

    public InternalSeatController(SeatService service) {
        this.service = service;
    }

    // Consulter une place
    @GetMapping("/{seatId}")
    public SeatDetailResponse get(@PathVariable Long seatId) {
        return SeatDetailResponse.from(service.getSeat(seatId));
    }

    // Bloquer une place pendant 5 minutes (409 si elle n'est pas disponible)
    @PostMapping("/{seatId}/lock")
    public SeatDetailResponse lock(@PathVariable Long seatId, @Valid @RequestBody LockSeatRequest request) {
        return SeatDetailResponse.from(service.lockSeat(seatId, request.matchId(), request.reservationId()));
    }

    // Confirmer l'achat d'une place (409 si le blocage a expiré ou appartient à une autre réservation)
    @PostMapping("/{seatId}/confirm")
    public SeatDetailResponse confirm(@PathVariable Long seatId, @Valid @RequestBody ReservationRequest request) {
        return SeatDetailResponse.from(service.confirmSeat(seatId, request.reservationId()));
    }

    // Libérer une place bloquée par une réservation
    @PostMapping("/{seatId}/release")
    public SeatDetailResponse release(@PathVariable Long seatId, @Valid @RequestBody ReservationRequest request) {
        return SeatDetailResponse.from(service.releaseSeat(seatId, request.reservationId()));
    }
}
