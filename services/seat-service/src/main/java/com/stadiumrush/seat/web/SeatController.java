package com.stadiumrush.seat.web;

import com.stadiumrush.seat.domain.SeatService;
import com.stadiumrush.seat.messaging.SeatEventPublisher;
import com.stadiumrush.seat.web.SeatDtos.OccupancyResponse;
import com.stadiumrush.seat.web.SeatDtos.PrepareSeatsRequest;
import com.stadiumrush.seat.web.SeatDtos.PrepareSeatsResponse;
import com.stadiumrush.seat.web.SeatDtos.SeatPlanResponse;
import jakarta.validation.Valid;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/seats")
public class SeatController {

    private final SeatService service;
    private final ObjectProvider<SeatEventPublisher> publisher;

    public SeatController(SeatService service, ObjectProvider<SeatEventPublisher> publisher) {
        this.service = service;
        this.publisher = publisher;
    }

    // ===== Client =====

    // Consulter le plan d'un match : sections, places numérotées et état de chaque place
    // Pour actualiser le plan, le client rappelle cet endpoint
    @GetMapping("/matches/{matchId}")
    public SeatPlanResponse plan(@PathVariable Long matchId) {
        return SeatPlanResponse.from(matchId, service.getPlan(matchId));
    }

    // ===== Administrateur =====

    // Préparer les places d'un match
    @PostMapping("/matches/{matchId}/prepare")
    @ResponseStatus(HttpStatus.CREATED)
    public PrepareSeatsResponse prepare(@PathVariable Long matchId, @Valid @RequestBody PrepareSeatsRequest request) {
        int created = service.prepareSeats(matchId, request.toLayout()).size();
        // Si Kafka est activé, on prévient le Match Service que les places sont prêtes
        publisher.ifAvailable(p -> p.seatsPrepared(matchId, created));
        return new PrepareSeatsResponse(matchId, created);
    }

    // Consulter l'occupation d'un match : places disponibles, bloquées et vendues
    @GetMapping("/matches/{matchId}/occupancy")
    public OccupancyResponse occupancy(@PathVariable Long matchId) {
        return OccupancyResponse.from(matchId, service.getOccupancy(matchId));
    }
}
