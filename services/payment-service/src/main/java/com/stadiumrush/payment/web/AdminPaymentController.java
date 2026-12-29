package com.stadiumrush.payment.web;

import com.stadiumrush.payment.domain.BankSimulator;
import com.stadiumrush.payment.domain.PaymentService;
import com.stadiumrush.payment.domain.PaymentStatus;
import com.stadiumrush.payment.domain.SimulationScenario;
import com.stadiumrush.payment.web.PaymentDtos.AdminPaymentResponse;
import com.stadiumrush.payment.web.PaymentDtos.RefundResponse;
import com.stadiumrush.payment.web.PaymentDtos.ScenarioRequest;
import com.stadiumrush.payment.web.PaymentDtos.ScenarioResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;

// Réservé au rôle ADMIN (voir SecurityConfig)
@Tag(name = "Suivi des paiements")
@RestController
@RequestMapping("/payments/admin")
public class AdminPaymentController {

    private final PaymentService paymentService;
    private final BankSimulator bank;

    public AdminPaymentController(PaymentService paymentService, BankSimulator bank) {
        this.paymentService = paymentService;
        this.bank = bank;
    }

    @Operation(summary = "Rechercher des paiements par statut, avec leurs tentatives", description = "Rôle ADMIN.")
    @GetMapping
    public List<AdminPaymentResponse> list(@RequestParam(required = false) Set<PaymentStatus> status) {
        Set<PaymentStatus> statuses = status == null || status.isEmpty()
                ? EnumSet.allOf(PaymentStatus.class)
                : status;
        return paymentService.listByStatus(statuses).stream()
                .map(AdminPaymentResponse::from)
                .toList();
    }

    @Operation(summary = "Lister les remboursements", description = "Rôle ADMIN.")
    @GetMapping("/refunds")
    public List<RefundResponse> refunds() {
        return paymentService.listRefunds().stream()
                .map(RefundResponse::from)
                .toList();
    }

    @Operation(summary = "Consulter le scénario de paiement par défaut", description = "Rôle ADMIN.")
    @GetMapping("/scenario")
    public ScenarioResponse scenario() {
        return new ScenarioResponse(bank.getDefaultScenario());
    }

    // Scénario appliqué quand la demande de paiement n'en précise pas
    @Operation(summary = "Changer le scénario de paiement par défaut",
            description = "Rôle ADMIN. SUCCESS, REFUSED, SLOW ou FAILURE.")
    @PutMapping("/scenario")
    public ScenarioResponse changeScenario(@Valid @RequestBody ScenarioRequest request) {
        bank.setDefaultScenario(SimulationScenario.parse(request.scenario()));
        return scenario();
    }
}
