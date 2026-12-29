package com.stadiumrush.notification.controller;

import com.stadiumrush.notification.dto.AttemptResponse;
import com.stadiumrush.notification.dto.DeliveryResponse;
import com.stadiumrush.notification.service.NotificationService;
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
@RestController
@RequestMapping("/notifications")
public class NotificationController {
    private final NotificationService notifications;

    public NotificationController(NotificationService notifications) {
        this.notifications = notifications;
    }

    @GetMapping("/health")
    public Map<String, String> health() {
        return Map.of("status", "UP");
    }

    @GetMapping("/me")
    public List<DeliveryResponse> mine(Principal principal) {
        return notifications.historyOf(principal.getName()).stream().map(DeliveryResponse::from).toList();
    }

    @GetMapping("/admin")
    public List<DeliveryResponse> history() {
        return notifications.history().stream().map(DeliveryResponse::from).toList();
    }

    @GetMapping("/admin/{ticketNumber}/attempts")
    public List<AttemptResponse> attempts(@PathVariable String ticketNumber) {
        return notifications.attempts(ticketNumber).stream().map(AttemptResponse::from).toList();
    }

    @PostMapping("/admin/{ticketNumber}/retry")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public void retry(@PathVariable String ticketNumber) {
        if (!notifications.retryNow(ticketNumber)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Cet e-mail est introuvable ou déjà envoyé");
        }
    }
}
