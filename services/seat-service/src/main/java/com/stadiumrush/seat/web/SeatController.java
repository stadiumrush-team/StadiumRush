package com.stadiumrush.seat.web;

import com.stadiumrush.seat.domain.SeatService;
import com.stadiumrush.seat.web.SeatDtos.PrepareSeatsRequest;
import com.stadiumrush.seat.web.SeatDtos.PrepareSeatsResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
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

    public SeatController(SeatService service) {
        this.service = service;
    }

    // ===== Administrateur =====

    // Préparer les places d'un match
    @PostMapping("/matches/{matchId}/prepare")
    @ResponseStatus(HttpStatus.CREATED)
    public PrepareSeatsResponse prepare(@PathVariable Long matchId, @Valid @RequestBody PrepareSeatsRequest request) {
        int created = service.prepareSeats(matchId, request.toLayout()).size();
        return new PrepareSeatsResponse(matchId, created);
    }
}
