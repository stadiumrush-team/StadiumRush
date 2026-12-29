package com.stadiumrush.notification.controller;

import com.stadiumrush.notification.dto.AttemptResponse;
import com.stadiumrush.notification.dto.DeliveryResponse;
import com.stadiumrush.notification.service.NotificationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.security.Principal;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

// Access rules are in config/SecurityConfig
@Tag(name = "E-mails")
@RestController
@RequestMapping("/notifications")
public class NotificationController {
    private final NotificationService notifications;

    public NotificationController(NotificationService notifications) {
        this.notifications = notifications;
    }

    @Operation(summary = "Vérifier que le service répond")
    @SecurityRequirements
    @GetMapping("/health")
    public Map<String, String> health() {
        return Map.of("status", "UP");
    }

    @Operation(summary = "Suivre l'envoi de ses propres billets")
    @GetMapping("/me")
    public List<DeliveryResponse> mine(Principal principal) {
        return notifications.historyOf(principal.getName()).stream().map(DeliveryResponse::from).toList();
    }

    @Operation(summary = "Les 200 derniers envois avec leur dernière erreur", description = "Rôle ADMIN.")
    @GetMapping("/admin")
    public List<DeliveryResponse> history() {
        return notifications.history().stream().map(DeliveryResponse::from).toList();
    }

    @Operation(summary = "Toutes les tentatives d'envoi d'un billet", description = "Rôle ADMIN.")
    @GetMapping("/admin/{ticketNumber}/attempts")
    public List<AttemptResponse> attempts(@PathVariable String ticketNumber) {
        return notifications.attempts(ticketNumber).stream().map(AttemptResponse::from).toList();
    }

    @Operation(summary = "Relancer l'envoi d'un billet", description = "Rôle ADMIN.")
    @ApiResponse(responseCode = "202", description = "Nouvel essai dans quelques secondes")
    @ApiResponse(responseCode = "409", description = "E-mail introuvable ou déjà envoyé")
    @PostMapping("/admin/{ticketNumber}/retry")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public void retry(@PathVariable String ticketNumber) {
        if (!notifications.retryNow(ticketNumber)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Cet e-mail est introuvable ou déjà envoyé");
        }
    }
}
