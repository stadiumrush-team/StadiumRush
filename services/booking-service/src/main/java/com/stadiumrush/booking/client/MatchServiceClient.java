package com.stadiumrush.booking.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

// Client OpenFeign vers le Match Service pour vérifier l'ouverture des ventes et récupérer le tarif serveur
@FeignClient(name = "match-service", url = "${booking.match-service.url:}")
public interface MatchServiceClient {

    @GetMapping("/matches/{id}")
    MatchSummaryResponse getMatch(@PathVariable("id") Long id);

    @GetMapping("/matches/{id}/prices")
    List<SectionPriceResponse> getPrices(@PathVariable("id") Long id);

    record MatchSummaryResponse(
            Long id,
            String homeTeam,
            String awayTeam,
            LocalDateTime kickoff,
            String stadiumName,
            String city,
            String status,
            LocalDateTime salesOpenAt,
            LocalDateTime salesCloseAt) {
    }

    record SectionPriceResponse(
            String sectionCode,
            String category,
            BigDecimal price,
            String currency) {
    }
}
