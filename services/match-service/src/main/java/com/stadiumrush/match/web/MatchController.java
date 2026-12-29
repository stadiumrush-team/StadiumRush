package com.stadiumrush.match.web;

import com.stadiumrush.match.domain.Match;
import com.stadiumrush.match.domain.MatchService;
import com.stadiumrush.match.web.MatchDtos.AdminMatchResponse;
import com.stadiumrush.match.web.MatchDtos.CreateMatchRequest;
import com.stadiumrush.match.web.MatchDtos.MatchResponse;
import com.stadiumrush.match.web.MatchDtos.PriceRequest;
import com.stadiumrush.match.web.MatchDtos.PriceResponse;
import com.stadiumrush.match.web.MatchDtos.SalesPeriodRequest;
import com.stadiumrush.match.web.MatchDtos.UpdateMatchRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/matches")
public class MatchController {

    private final MatchService service;

    public MatchController(MatchService service) {
        this.service = service;
    }

    // ===== Client =====

    // Consulter la liste des matchs publiés
    @GetMapping
    public List<MatchResponse> list() {
        return service.listPublished().stream()
                .map(MatchResponse::from)
                .toList();
    }

    // Consulter le détail d'un match
    @GetMapping("/{id}")
    public MatchResponse detail(@PathVariable Long id) {
        return MatchResponse.from(service.getDetail(id));
    }

    // Consulter les tarifs par section
    @GetMapping("/{id}/prices")
    public List<PriceResponse> prices(@PathVariable Long id) {
        return service.getPrices(id).stream()
                .map(PriceResponse::from)
                .toList();
    }

    // ===== Administrateur =====

    // Tous les matchs, brouillons compris, avec les sections et leurs tarifs
    @GetMapping("/admin")
    public List<AdminMatchResponse> listForAdmin() {
        return service.listAll().stream()
                .map(match -> AdminMatchResponse.from(match, service.getSectionsWithPrices(match)))
                .toList();
    }

    // Un match avec les sections de son stade et leurs tarifs
    @GetMapping("/admin/{id}")
    public AdminMatchResponse detailForAdmin(@PathVariable Long id) {
        Match match = service.getDetail(id);
        return AdminMatchResponse.from(match, service.getSectionsWithPrices(match));
    }

    // Créer un match
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public MatchResponse create(@Valid @RequestBody CreateMatchRequest request) {
        return MatchResponse.from(service.createMatch(
                request.homeTeam(), request.awayTeam(), request.kickoff(), request.stadiumId()));
    }

    // Modifier un match
    @PutMapping("/{id}")
    public MatchResponse update(@PathVariable Long id, @Valid @RequestBody UpdateMatchRequest request) {
        return MatchResponse.from(service.updateMatch(
                id, request.homeTeam(), request.awayTeam(), request.kickoff()));
    }

    // Définir la période de vente
    @PutMapping("/{id}/sales-period")
    public MatchResponse salesPeriod(@PathVariable Long id, @Valid @RequestBody SalesPeriodRequest request) {
        return MatchResponse.from(service.defineSalesPeriod(id, request.openAt(), request.closeAt()));
    }

    // Ouvrir les ventes
    @PostMapping("/{id}/open-sales")
    public MatchResponse openSales(@PathVariable Long id) {
        return MatchResponse.from(service.openSales(id));
    }

    // Fermer les ventes
    @PostMapping("/{id}/close-sales")
    public MatchResponse closeSales(@PathVariable Long id) {
        return MatchResponse.from(service.closeSales(id));
    }

    // Définir le tarif d'une section
    @PutMapping("/{id}/prices")
    public PriceResponse definePrice(@PathVariable Long id, @Valid @RequestBody PriceRequest request) {
        return PriceResponse.from(service.definePrice(
                id, request.sectionId(), request.price(), request.currency()));
    }
}