package com.stadiumrush.ticket.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

import java.time.LocalDateTime;

// Client OpenFeign vers le Match Service pour enrichir les informations du billet (équipes, stade, horaire)
@FeignClient(name = "match-service", url = "${ticket.match-service.url:}")
public interface MatchServiceClient {

    @GetMapping("/matches/{id}")
    MatchSummaryResponse getMatch(@PathVariable("id") Long id);

    record MatchSummaryResponse(
            Long id,
            String homeTeam,
            String awayTeam,
            LocalDateTime kickoff,
            String stadiumName,
            String city,
            String status) {
    }
}
