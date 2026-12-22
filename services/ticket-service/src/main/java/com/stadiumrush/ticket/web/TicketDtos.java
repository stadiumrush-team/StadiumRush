package com.stadiumrush.ticket.web;

import com.stadiumrush.ticket.domain.Ticket;
import com.stadiumrush.ticket.domain.TicketService.IssueCommand;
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

    // Appelé par Booking Service / démo tant que Kafka n'est pas activé
    public record IssueTicketRequest(
            @NotNull UUID reservationId,
            @NotNull Long matchId,
            Long seatId,
            String userId,
            String sectionCode,
            String rowLabel,
            Integer number,
            String seatLabel,
            String homeTeam,
            String awayTeam,
            String stadiumName,
            LocalDateTime kickoff,
            BigDecimal price,
            String currency) {

        public IssueCommand toCommand(String resolvedUserId) {
            return new IssueCommand(
                    reservationId,
                    matchId,
                    seatId,
                    resolvedUserId,
                    sectionCode,
                    rowLabel,
                    number,
                    seatLabel,
                    homeTeam,
                    awayTeam,
                    stadiumName,
                    kickoff,
                    price,
                    currency);
        }
    }

    public record ValidateTicketRequest(@NotBlank String code) {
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
