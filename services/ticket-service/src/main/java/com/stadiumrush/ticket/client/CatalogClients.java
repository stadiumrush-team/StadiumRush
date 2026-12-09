package com.stadiumrush.ticket.client;

import java.time.LocalDateTime;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

/** Labels printed on the ticket, read once when the ticket is issued. */
public final class CatalogClients {

    private CatalogClients() {
    }

    @FeignClient(name = "match-service")
    public interface MatchClient {
        @GetMapping("/internal/matches/{id}/summary")
        MatchSummary summary(@PathVariable Long id);
    }

    @FeignClient(name = "seat-service")
    public interface SeatClient {
        @GetMapping("/internal/seats/{id}")
        SeatInfo get(@PathVariable Long id);
    }

    public record MatchSummary(Long id, String matchLabel, String stadiumName, String city, LocalDateTime kickoff) {
    }

    public record SeatInfo(Long id, Long matchId, String sectionCode, String rowLabel, int number, String label) {
    }
}
