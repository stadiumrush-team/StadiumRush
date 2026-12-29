package com.stadiumrush.ticket.web;

import com.stadiumrush.ticket.domain.Ticket;
import com.stadiumrush.ticket.domain.TicketService;
import com.stadiumrush.ticket.domain.TicketService.IssueResult;
import com.stadiumrush.ticket.messaging.TicketEventPublisher;
import com.stadiumrush.ticket.web.TicketDtos.IssueTicketRequest;
import com.stadiumrush.ticket.web.TicketDtos.TicketResponse;
import com.stadiumrush.ticket.web.TicketDtos.ValidateTicketRequest;
import jakarta.validation.Valid;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/tickets")
public class TicketController {

    private final TicketService service;
    private final ObjectProvider<TicketEventPublisher> publisher;

    public TicketController(TicketService service, ObjectProvider<TicketEventPublisher> publisher) {
        this.service = service;
        this.publisher = publisher;
    }

    // Consulter les billets du client connecté (JWT sub, ou X-User-Id / userId en dev)
    @GetMapping("/me")
    public List<TicketResponse> mine(
            @RequestHeader(value = "X-User-Id", required = false) String userHeader,
            @RequestParam(required = false) String userId,
            Authentication authentication) {
        String owner = resolveUser(authentication, userHeader, userId);
        return service.listByUser(owner).stream()
                .map(TicketResponse::from)
                .toList();
    }

    @GetMapping("/{id}")
    public TicketResponse detail(
            @PathVariable UUID id,
            @RequestHeader(value = "X-User-Id", required = false) String userHeader,
            @RequestParam(required = false) String userId,
            Authentication authentication) {
        String requester = resolveUser(authentication, userHeader, userId);
        Ticket ticket = service.getAuthorized(id, requester, isAdmin(authentication));
        return TicketResponse.from(ticket);
    }

    @GetMapping("/reservation/{reservationId}")
    public TicketResponse byReservation(
            @PathVariable UUID reservationId,
            @RequestHeader(value = "X-User-Id", required = false) String userHeader,
            @RequestParam(required = false) String userId,
            Authentication authentication) {
        String requester = resolveUser(authentication, userHeader, userId);
        Ticket ticket = service.getByReservationAuthorized(reservationId, requester, isAdmin(authentication));
        return TicketResponse.from(ticket);
    }

    // Vue Admin : consulter les billets émis par match
    @GetMapping("/match/{matchId}")
    public List<TicketResponse> byMatch(@PathVariable Long matchId) {
        return service.listByMatch(matchId).stream()
                .map(TicketResponse::from)
                .toList();
    }

    // Émission HTTP pour une réservation confirmée, utile tant que Kafka est désactivé. Un seul billet par réservation.
    @PostMapping
    public ResponseEntity<TicketResponse> issue(
            @Valid @RequestBody IssueTicketRequest request,
            @RequestHeader(value = "X-User-Id", required = false) String userHeader,
            Authentication authentication) {
        String requester = resolveUserForIssue(authentication, userHeader, request.userId());
        IssueResult result = service.issueForBooking(
                request.reservationId(), requester, isAdmin(authentication));
        if (result.created()) {
            publisher.ifAvailable(p -> p.ticketIssued(result.ticket()));
        }
        return ResponseEntity
                .status(result.created() ? HttpStatus.CREATED : HttpStatus.OK)
                .body(TicketResponse.from(result.ticket()));
    }

    // Contrôle à l'entrée par l'administrateur (F10) : VALID -> USED, refus au second scan
    @PostMapping("/validate")
    public TicketResponse validate(@Valid @RequestBody ValidateTicketRequest request) {
        return TicketResponse.from(service.validate(request.code(), request.matchId()));
    }

    private String resolveUser(Authentication authentication, String header, String userId) {
        if (authentication != null && authentication.isAuthenticated()
                && authentication.getName() != null
                && !"anonymousUser".equals(authentication.getName())) {
            return authentication.getName();
        }
        if (header != null && !header.isBlank()) {
            return header;
        }
        if (userId != null && !userId.isBlank()) {
            return userId;
        }
        throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentification requise");
    }

    private String resolveUserForIssue(Authentication authentication, String header, String requestUserId) {
        if (authentication != null && authentication.isAuthenticated()
                && authentication.getName() != null
                && !"anonymousUser".equals(authentication.getName())) {
            return authentication.getName();
        }
        if (requestUserId != null && !requestUserId.isBlank()) {
            return requestUserId;
        }
        if (header != null && !header.isBlank()) {
            return header;
        }
        throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentification requise");
    }

    private boolean isAdmin(Authentication authentication) {
        if (authentication == null) {
            return false;
        }
        return authentication.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .anyMatch("ROLE_ADMIN"::equals);
    }
}
