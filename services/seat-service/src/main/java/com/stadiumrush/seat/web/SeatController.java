package com.stadiumrush.seat.web;

import java.time.Instant;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.stadiumrush.seat.client.MatchClient;
import com.stadiumrush.seat.domain.MatchSeat;
import com.stadiumrush.seat.domain.SeatService;
import com.stadiumrush.seat.domain.SeatStatus;
import com.stadiumrush.seat.messaging.SeatEvents;

import io.swagger.v3.oas.annotations.Operation;

@RestController
class SeatController {

    private final SeatService service;
    private final MatchClient matchClient;
    private final SeatEvents events;

    SeatController(SeatService service, MatchClient matchClient, SeatEvents events) {
        this.service = service;
        this.matchClient = matchClient;
        this.events = events;
    }

    /** A seat as the client sees it. Who holds a lock is not exposed. */
    record SeatView(Long id, String sectionCode, String rowLabel, int number, String label, SeatStatus status) {
        static SeatView of(MatchSeat s) {
            // An expired lock not yet swept by the scheduler is already free for the client.
            SeatStatus shown = s.isLockExpired(Instant.now()) ? SeatStatus.AVAILABLE : s.getStatus();
            return new SeatView(s.getId(), s.getSectionCode(), s.getRowLabel(), s.getNumber(), s.label(), shown);
        }
    }

    record Occupancy(Long matchId, Map<SeatStatus, Long> total, Map<String, Map<SeatStatus, Long>> bySection) {
    }

    @GetMapping("/seats")
    @Operation(summary = "Plan d'un match : sections, places numérotées et état de chaque place")
    List<SeatView> plan(@RequestParam Long matchId) {
        return service.plan(matchId).stream().map(SeatView::of).toList();
    }

    @GetMapping("/seats/occupancy")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Nombre de places disponibles, bloquées et vendues")
    Occupancy occupancy(@RequestParam Long matchId) {
        Map<SeatStatus, Long> total = new EnumMap<>(SeatStatus.class);
        Map<String, Map<SeatStatus, Long>> bySection = new LinkedHashMap<>();
        for (SeatStatus st : SeatStatus.values()) {
            total.put(st, 0L);
        }
        for (Object[] row : service.occupancy(matchId)) {
            String section = (String) row[0];
            SeatStatus status = (SeatStatus) row[1];
            long count = (Long) row[2];
            total.merge(status, count, Long::sum);
            bySection.computeIfAbsent(section, k -> new EnumMap<>(SeatStatus.class)).put(status, count);
        }
        return new Occupancy(matchId, total, bySection);
    }

    @PostMapping("/seats/matches/{matchId}/prepare")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Préparer les places d'un match (sans attendre l'événement Kafka)")
    Map<String, Object> prepare(@PathVariable Long matchId) {
        int created = service.prepare(matchClient.layout(matchId));
        events.publishPrepared(matchId, created);
        return Map.of("matchId", matchId, "created", created);
    }
}
