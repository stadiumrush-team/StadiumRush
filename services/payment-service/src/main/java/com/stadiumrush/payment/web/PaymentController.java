package com.stadiumrush.payment.web;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.stadiumrush.payment.domain.Payment;
import com.stadiumrush.payment.domain.PaymentService;
import com.stadiumrush.payment.domain.PaymentSimulator;
import com.stadiumrush.payment.domain.PaymentStatus;
import com.stadiumrush.payment.domain.Refund;
import com.stadiumrush.payment.domain.SimulationScenario;

import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.constraints.NotNull;

/** Administrator views. Clients pay through Booking Service (POST /bookings/{id}/pay). */
@RestController
@RequestMapping("/payments")
@PreAuthorize("hasRole('ADMIN')")
class PaymentController {

    private final PaymentService service;
    private final PaymentSimulator simulator;

    PaymentController(PaymentService service, PaymentSimulator simulator) {
        this.service = service;
        this.simulator = simulator;
    }

    record ScenarioRequest(@NotNull SimulationScenario scenario) {
    }

    @GetMapping
    @Operation(summary = "Paiements et leurs tentatives, filtrables par état (en attente, refusés, réussis...)")
    List<Payment> list(@RequestParam(required = false) PaymentStatus status) {
        return service.list(status);
    }

    @GetMapping("/{id}")
    Payment get(@PathVariable UUID id) {
        return service.get(id);
    }

    @GetMapping("/refunds")
    @Operation(summary = "Remboursements simulés")
    List<Refund> refunds() {
        return service.refunds();
    }

    @GetMapping("/simulation")
    Map<String, SimulationScenario> scenario() {
        return Map.of("scenario", simulator.scenario());
    }

    @PutMapping("/simulation")
    @Operation(summary = "Choisir le scénario de simulation : SUCCESS, REFUSAL ou SLOW_RESPONSE")
    Map<String, SimulationScenario> setScenario(@RequestBody ScenarioRequest request) {
        simulator.setScenario(request.scenario());
        return Map.of("scenario", simulator.scenario());
    }
}
