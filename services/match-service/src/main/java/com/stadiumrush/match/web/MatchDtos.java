package com.stadiumrush.match.web;

import com.stadiumrush.match.domain.Match;
import com.stadiumrush.match.domain.MatchStatus;
import com.stadiumrush.match.domain.SectionPrice;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public final class MatchDtos {

    private MatchDtos() {
    }

    // Ce que l'admin envoie pour créer un match
    public record CreateMatchRequest(
            @NotBlank String homeTeam,
            @NotBlank String awayTeam,
            @NotNull LocalDateTime kickoff,
            @NotNull Long stadiumId) {
    }

    // Ce que l'admin envoie pour modifier un match
    public record UpdateMatchRequest(
            @NotBlank String homeTeam,
            @NotBlank String awayTeam,
            @NotNull LocalDateTime kickoff) {
    }

    // Ce que l'admin envoie pour définir la période de vente
    public record SalesPeriodRequest(
            @NotNull LocalDateTime openAt,
            @NotNull LocalDateTime closeAt) {
    }

    // Ce que l'admin envoie pour définir un tarif
    public record PriceRequest(
            @NotNull Long sectionId,
            @NotNull @Positive BigDecimal price,
            @NotBlank String currency) {
    }

    // Ce que l'API renvoie pour un match
    public record MatchResponse(
            Long id,
            String homeTeam,
            String awayTeam,
            LocalDateTime kickoff,
            String stadiumName,
            String city,
            MatchStatus status,
            LocalDateTime salesOpenAt,
            LocalDateTime salesCloseAt) {

        public static MatchResponse from(Match match) {
            return new MatchResponse(
                    match.getId(),
                    match.getHomeTeam(),
                    match.getAwayTeam(),
                    match.getKickoff(),
                    match.getStadium().getName(),
                    match.getStadium().getCity(),
                    match.getStatus(),
                    match.getSalesOpenAt(),
                    match.getSalesCloseAt());
        }
    }

    // Ce que l'API renvoie pour un tarif
    public record PriceResponse(
            String sectionCode,
            String category,
            BigDecimal price,
            String currency) {

        public static PriceResponse from(SectionPrice sectionPrice) {
            return new PriceResponse(
                    sectionPrice.getSection().getCode(),
                    sectionPrice.getSection().getCategory(),
                    sectionPrice.getPrice(),
                    sectionPrice.getCurrency());
        }
    }
}