package com.stadiumrush.seat.web;

import com.stadiumrush.seat.domain.MatchSeat;
import com.stadiumrush.seat.domain.SeatService.Occupancy;
import com.stadiumrush.seat.domain.SeatService.SectionLayout;
import com.stadiumrush.seat.domain.SeatStatus;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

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

    // Une place telle que le client la voit (sans la réservation qui la bloque)
    public record SeatResponse(
            Long id,
            String rowLabel,
            int seatNumber,
            String label,
            SeatStatus status) {

        public static SeatResponse from(MatchSeat seat, LocalDateTime now) {
            return new SeatResponse(
                    seat.getId(),
                    seat.getRowLabel(),
                    seat.getSeatNumber(),
                    seat.getLabel(),
                    seat.statusAt(now));
        }
    }

    // Une section du plan avec ses places
    public record SectionPlanResponse(
            String sectionCode,
            List<SeatResponse> seats) {
    }

    // Ce que l'API renvoie pour le plan d'un match
    public record SeatPlanResponse(
            Long matchId,
            List<SectionPlanResponse> sections) {

        public static SeatPlanResponse from(Long matchId, List<MatchSeat> seats) {
            LocalDateTime now = LocalDateTime.now();
            Map<String, List<SeatResponse>> bySection = new LinkedHashMap<>();
            for (MatchSeat seat : seats) {
                bySection.computeIfAbsent(seat.getSectionCode(), code -> new ArrayList<>())
                        .add(SeatResponse.from(seat, now));
            }
            return new SeatPlanResponse(matchId, bySection.entrySet().stream()
                    .map(e -> new SectionPlanResponse(e.getKey(), e.getValue()))
                    .toList());
        }
    }

    // Ce que l'API renvoie pour l'occupation d'un match
    public record OccupancyResponse(
            Long matchId,
            long available,
            long locked,
            long sold,
            Map<String, Map<SeatStatus, Long>> bySection) {

        public static OccupancyResponse from(Long matchId, Occupancy occupancy) {
            return new OccupancyResponse(
                    matchId,
                    occupancy.total().get(SeatStatus.AVAILABLE),
                    occupancy.total().get(SeatStatus.LOCKED),
                    occupancy.total().get(SeatStatus.SOLD),
                    occupancy.bySection());
        }
    }

    // Ce que le Booking Service envoie pour bloquer une place
    public record LockSeatRequest(
            @NotNull Long matchId,
            @NotNull UUID reservationId) {
    }

    // Ce que le Booking Service envoie pour confirmer ou libérer une place
    public record ReservationRequest(
            @NotNull UUID reservationId) {
    }

    // Une place telle que les autres services la voient
    public record SeatDetailResponse(
            Long id,
            Long matchId,
            String sectionCode,
            String rowLabel,
            int seatNumber,
            String label,
            SeatStatus status,
            UUID reservationId,
            LocalDateTime lockExpiresAt) {

        public static SeatDetailResponse from(MatchSeat seat) {
            return new SeatDetailResponse(
                    seat.getId(),
                    seat.getMatchId(),
                    seat.getSectionCode(),
                    seat.getRowLabel(),
                    seat.getSeatNumber(),
                    seat.getLabel(),
                    seat.statusAt(LocalDateTime.now()),
                    seat.getReservationId(),
                    seat.getLockExpiresAt());
        }
    }
}
