package com.stadiumrush.seat.web;

import com.stadiumrush.seat.domain.SeatService.SectionLayout;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Positive;

import java.util.List;

public final class SeatDtos {

    private SeatDtos() {
    }

    // Ce que l'admin envoie pour préparer les places d'un match
    public record PrepareSeatsRequest(
            @NotEmpty List<@Valid SectionRequest> sections) {

        public List<SectionLayout> toLayout() {
            return sections.stream()
                    .map(s -> new SectionLayout(s.code(), s.rowCount(), s.seatsPerRow()))
                    .toList();
        }
    }

    // Une section du stade
    public record SectionRequest(
            @NotBlank String code,
            @Positive int rowCount,
            @Positive int seatsPerRow) {
    }

    // Ce que l'API renvoie après la préparation des places
    public record PrepareSeatsResponse(
            Long matchId,
            int createdSeats) {
    }
}
