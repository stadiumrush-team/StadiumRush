package com.stadiumrush.match.web;

import java.time.LocalDateTime;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.stadiumrush.common.events.MatchCreated;
import com.stadiumrush.match.domain.Match;
import com.stadiumrush.match.domain.MatchService;
import com.stadiumrush.match.messaging.MatchEvents;
import com.stadiumrush.match.web.MatchDtos.PricingView;

import io.swagger.v3.oas.annotations.Hidden;

/** Service-to-service endpoints (OpenFeign). Not routed by the Gateway. */
@Hidden
@RestController
@RequestMapping("/internal/matches")
class InternalMatchController {

    private final MatchService service;

    InternalMatchController(MatchService service) {
        this.service = service;
    }

    @GetMapping("/{id}/pricing")
    PricingView pricing(@PathVariable Long id, @RequestParam String sectionCode) {
        return service.pricing(id, sectionCode);
    }

    /** Labels printed on the ticket. */
    @GetMapping("/{id}/summary")
    MatchSummary summary(@PathVariable Long id) {
        Match m = service.get(id);
        return new MatchSummary(m.getId(), m.label(), m.getStadium().getName(), m.getStadium().getCity(), m.getKickoff());
    }

    record MatchSummary(Long id, String matchLabel, String stadiumName, String city, LocalDateTime kickoff) {
    }

    @GetMapping("/{id}/layout")
    MatchCreated layout(@PathVariable Long id) {
        return MatchEvents.layoutOf(service.get(id));
    }
}
