package com.stadiumrush.match.web;

import java.time.Instant;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.stadiumrush.common.security.CurrentUser;
import com.stadiumrush.match.domain.Match;
import com.stadiumrush.match.domain.MatchService;
import com.stadiumrush.match.domain.SalesReport;
import com.stadiumrush.match.web.MatchDtos.CreateMatchRequest;
import com.stadiumrush.match.web.MatchDtos.DashboardLine;
import com.stadiumrush.match.web.MatchDtos.MatchView;
import com.stadiumrush.match.web.MatchDtos.PriceRequest;
import com.stadiumrush.match.web.MatchDtos.ReportRequest;
import com.stadiumrush.match.web.MatchDtos.SalesPeriodRequest;
import com.stadiumrush.match.web.MatchDtos.StadiumView;
import com.stadiumrush.match.web.MatchDtos.UpdateMatchRequest;

import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;

@RestController
public class MatchController {

    private final MatchService service;

    MatchController(MatchService service) {
        this.service = service;
    }

    @GetMapping("/matches")
    @Operation(summary = "Liste des matchs (les brouillons ne sont visibles que par un administrateur)")
    List<MatchView> list(@AuthenticationPrincipal Jwt jwt) {
        return service.list(isAdmin(jwt)).stream().map(this::view).toList();
    }

    @GetMapping("/matches/{id}")
    @Operation(summary = "Détail d'un match avec ses tarifs par section")
    MatchView get(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt) {
        return view(service.get(id, isAdmin(jwt)));
    }

    @GetMapping("/stadiums")
    List<StadiumView> stadiums() {
        return service.stadiums().stream().map(StadiumView::of).toList();
    }

    @PostMapping("/matches")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Créer un match (publie « match créé » sur Kafka)")
    MatchView create(@Valid @RequestBody CreateMatchRequest request) {
        return view(service.create(request));
    }

    @PutMapping("/matches/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    MatchView update(@PathVariable Long id, @Valid @RequestBody UpdateMatchRequest request) {
        return view(service.update(id, request));
    }

    @PutMapping("/matches/{id}/prices")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Définir les tarifs par section")
    MatchView prices(@PathVariable Long id, @RequestBody List<@Valid PriceRequest> prices) {
        return view(service.setPrices(id, prices));
    }

    @PutMapping("/matches/{id}/sales-period")
    @PreAuthorize("hasRole('ADMIN')")
    MatchView salesPeriod(@PathVariable Long id, @RequestBody SalesPeriodRequest request) {
        return view(service.setSalesPeriod(id, request.salesOpenAt(), request.salesCloseAt()));
    }

    @PostMapping("/matches/{id}/open-sales")
    @PreAuthorize("hasRole('ADMIN')")
    MatchView openSales(@PathVariable Long id) {
        return view(service.openSales(id));
    }

    @PostMapping("/matches/{id}/close-sales")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Fermer les ventes (les blocages déjà accordés restent valides, RG07)")
    MatchView closeSales(@PathVariable Long id) {
        return view(service.closeSales(id));
    }

    @GetMapping("/matches/dashboard")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Tableau de bord des ventes")
    List<DashboardLine> dashboard() {
        return service.dashboard();
    }

    @PostMapping("/matches/{id}/reports")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Générer le rapport de ventes du match")
    SalesReport generateReport(@PathVariable Long id, @RequestBody(required = false) ReportRequest request) {
        return request == null ? service.generateReport(id, null, null)
                : service.generateReport(id, request.periodStart(), request.periodEnd());
    }

    @GetMapping("/matches/{id}/reports")
    @PreAuthorize("hasRole('ADMIN')")
    List<SalesReport> reports(@PathVariable Long id) {
        return service.reports(id);
    }

    private MatchView view(Match m) {
        return MatchView.of(m, m.isSalesOpen(Instant.now()));
    }

    private static boolean isAdmin(Jwt jwt) {
        return jwt != null && CurrentUser.from(jwt).admin();
    }
}
