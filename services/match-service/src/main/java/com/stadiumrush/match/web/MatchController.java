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
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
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

@Tag(name = "Matchs")
@RestController
@RequestMapping("/matches")
public class MatchController {

    private final MatchService service;

    public MatchController(MatchService service) {
        this.service = service;
    }

    // ===== Client =====

    @Operation(summary = "Consulter la liste des matchs publiés")
    @SecurityRequirements
    @GetMapping
    public List<MatchResponse> list() {
        return service.listPublished().stream()
                .map(MatchResponse::from)
                .toList();
    }

    @Operation(summary = "Consulter le détail d'un match")
    @SecurityRequirements
    @GetMapping("/{id}")
    public MatchResponse detail(@PathVariable Long id) {
        return MatchResponse.from(service.getDetail(id));
    }

    @Operation(summary = "Consulter les tarifs par section")
    @SecurityRequirements
    @GetMapping("/{id}/prices")
    public List<PriceResponse> prices(@PathVariable Long id) {
        return service.getPrices(id).stream()
                .map(PriceResponse::from)
                .toList();
    }

    // ===== Administrateur =====

    @Operation(summary = "Tous les matchs, brouillons compris, avec les sections et leurs tarifs",
            description = "Rôle ADMIN.")
    @GetMapping("/admin")
    public List<AdminMatchResponse> listForAdmin() {
        return service.listAll().stream()
                .map(match -> AdminMatchResponse.from(match, service.getSectionsWithPrices(match)))
                .toList();
    }

    @Operation(summary = "Un match avec les sections de son stade et leurs tarifs", description = "Rôle ADMIN.")
    @GetMapping("/admin/{id}")
    public AdminMatchResponse detailForAdmin(@PathVariable Long id) {
        Match match = service.getDetail(id);
        return AdminMatchResponse.from(match, service.getSectionsWithPrices(match));
    }

    @Operation(summary = "Créer un match",
            description = "Rôle ADMIN. Le match est un brouillon : il devient visible à l'ouverture des ventes.")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public MatchResponse create(@Valid @RequestBody CreateMatchRequest request) {
        return MatchResponse.from(service.createMatch(
                request.homeTeam(), request.awayTeam(), request.kickoff(), request.stadiumId()));
    }

    @Operation(summary = "Modifier un match", description = "Rôle ADMIN.")
    @PutMapping("/{id}")
    public MatchResponse update(@PathVariable Long id, @Valid @RequestBody UpdateMatchRequest request) {
        return MatchResponse.from(service.updateMatch(
                id, request.homeTeam(), request.awayTeam(), request.kickoff()));
    }

    @Operation(summary = "Définir la période de vente", description = "Rôle ADMIN.")
    @PutMapping("/{id}/sales-period")
    public MatchResponse salesPeriod(@PathVariable Long id, @Valid @RequestBody SalesPeriodRequest request) {
        return MatchResponse.from(service.defineSalesPeriod(id, request.openAt(), request.closeAt()));
    }

    @Operation(summary = "Ouvrir les ventes", description = "Rôle ADMIN.")
    @PostMapping("/{id}/open-sales")
    public MatchResponse openSales(@PathVariable Long id) {
        return MatchResponse.from(service.openSales(id));
    }

    @Operation(summary = "Fermer les ventes", description = "Rôle ADMIN.")
    @PostMapping("/{id}/close-sales")
    public MatchResponse closeSales(@PathVariable Long id) {
        return MatchResponse.from(service.closeSales(id));
    }

    @Operation(summary = "Définir le tarif d'une section", description = "Rôle ADMIN.")
    @PutMapping("/{id}/prices")
    public PriceResponse definePrice(@PathVariable Long id, @Valid @RequestBody PriceRequest request) {
        return PriceResponse.from(service.definePrice(
                id, request.sectionId(), request.price(), request.currency()));
    }
}