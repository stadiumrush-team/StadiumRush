package com.stadiumrush.ticket.web;

import java.util.List;
import java.util.UUID;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.stadiumrush.common.security.CurrentUser;
import com.stadiumrush.ticket.domain.Ticket;
import com.stadiumrush.ticket.domain.TicketService;

import io.swagger.v3.oas.annotations.Operation;

@RestController
@RequestMapping("/tickets")
class TicketController {

    private final TicketService service;

    TicketController(TicketService service) {
        this.service = service;
    }

    @GetMapping("/me")
    @Operation(summary = "Mes billets (espace personnel, REC09)")
    List<Ticket> mine(@AuthenticationPrincipal Jwt jwt) {
        return service.mine(CurrentUser.from(jwt));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Détail d'un billet : match, stade, place et identifiant unique")
    Ticket get(@PathVariable UUID id, @AuthenticationPrincipal Jwt jwt) {
        return service.get(CurrentUser.from(jwt), id);
    }

    @GetMapping
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Billets émis, par match")
    List<Ticket> byMatch(@RequestParam(required = false) Long matchId) {
        return service.byMatch(matchId);
    }
}
