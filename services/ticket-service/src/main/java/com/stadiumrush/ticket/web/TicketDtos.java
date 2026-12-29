package com.stadiumrush.ticket.web;

import com.stadiumrush.ticket.domain.Ticket;
import com.stadiumrush.ticket.domain.TicketStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.UUID;

public final class TicketDtos {

    private TicketDtos() {
    }

    // Seule la réservation compte : les autres informations du billet viennent de booking-service.
    // userId ne sert qu'en dev local, quand la sécurité est désactivée.
    public record IssueTicketRequest(
            @NotNull UUID reservationId,
            String userId) {
    }

    // matchId est facultatif : s'il est donné, seul un billet de ce match est accepté
    public record ValidateTicketRequest(@NotBlank String code, Long matchId) {
    }

    public record TicketResponse(
            UUID id,
            String ticketCode,
            UUID reservationId,
            Long matchId,
            Long seatId,
            String userId,
            String sectionCode,
            String rowLabel,
            Integer number,
            String seatLabel,
            String qrCode,
            TicketStatus status,
            Instant issuedAt,
            Instant validatedAt,
            String homeTeam,
            String awayTeam,
            String matchLabel,
            String stadiumName,
            LocalDateTime kickoff,
            BigDecimal price,
            String currency) {

        public static TicketResponse from(Ticket ticket) {
            return new TicketResponse(
                    ticket.getId(),
                    ticket.getTicketCode(),
                    ticket.getReservationId(),
                    ticket.getMatchId(),
                    ticket.getSeatId(),
                    ticket.getUserId(),
                    ticket.getSectionCode(),
                    ticket.getRowLabel(),
                    ticket.getSeatNumber(),
                    ticket.getSeatLabel(),
                    ticket.getQrCode(),
                    ticket.getStatus(),
                    ticket.getIssuedAt(),
                    ticket.getValidatedAt(),
                    ticket.getHomeTeam(),
                    ticket.getAwayTeam(),
                    ticket.getMatchLabel(),
                    ticket.getStadiumName(),
                    ticket.getKickoff(),
                    ticket.getPrice(),
                    ticket.getCurrency());
        }
    }
}
