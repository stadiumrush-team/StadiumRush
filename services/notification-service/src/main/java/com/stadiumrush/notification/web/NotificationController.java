package com.stadiumrush.notification.web;

import java.util.List;
import java.util.UUID;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.stadiumrush.notification.domain.DeliveryAttempt;
import com.stadiumrush.notification.domain.Notification;
import com.stadiumrush.notification.domain.NotificationService;
import com.stadiumrush.notification.domain.NotificationStatus;

import io.swagger.v3.oas.annotations.Operation;

@RestController
@RequestMapping("/notifications")
@PreAuthorize("hasRole('ADMIN')")
class NotificationController {

    private final NotificationService service;

    NotificationController(NotificationService service) {
        this.service = service;
    }

    @GetMapping
    @Operation(summary = "Historique des envois, filtrable par état (SENT, FAILED, PENDING)")
    List<Notification> list(@RequestParam(required = false) NotificationStatus status) {
        return service.list(status);
    }

    @GetMapping("/{id}")
    Notification get(@PathVariable UUID id) {
        return service.get(id);
    }

    @GetMapping("/{id}/attempts")
    @Operation(summary = "Tentatives d'envoi d'un message")
    List<DeliveryAttempt> attempts(@PathVariable UUID id) {
        return service.get(id).getAttempts();
    }

    @PostMapping("/{id}/retry")
    @Operation(summary = "Relancer un envoi échoué")
    Notification retry(@PathVariable UUID id) {
        return service.retry(id);
    }
}
