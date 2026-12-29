package com.stadiumrush.payment.web;

import com.stadiumrush.payment.domain.Payment;
import com.stadiumrush.payment.domain.PaymentService;
import com.stadiumrush.payment.domain.SimulationScenario;
import com.stadiumrush.payment.web.PaymentDtos.ChargeRequest;
import com.stadiumrush.payment.web.PaymentDtos.ChargeResponse;
import com.stadiumrush.payment.web.PaymentDtos.PaymentResponse;
import io.swagger.v3.oas.annotations.Hidden;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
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
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.UUID;

@Tag(name = "Paiements")
@RestController
@RequestMapping("/payments")
public class PaymentController {

    private final PaymentService paymentService;

    public PaymentController(PaymentService paymentService) {
        this.paymentService = paymentService;
    }

    // Appelé par booking-service, qui fixe le montant. Cet endpoint ne passe pas par le Gateway.
    // Un refus répond 200 (booking-service lit le statut) ; une panne répond 503 pour son circuit breaker.
    @Hidden
    @PostMapping("/charge")
    public ResponseEntity<ChargeResponse> charge(
            @Valid @RequestBody ChargeRequest request,
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        SimulationScenario scenario = request.scenario() != null && !request.scenario().isBlank()
                ? SimulationScenario.parse(request.scenario())
                : null;
        Payment payment = paymentService.charge(request.toCommand(idempotencyKey), scenario);
        HttpStatus status = switch (payment.getStatus()) {
            case PENDING, TO_VERIFY -> HttpStatus.ACCEPTED;
            case UNAVAILABLE -> HttpStatus.SERVICE_UNAVAILABLE;
            case SUCCEEDED, REFUSED, REFUNDED -> HttpStatus.OK;
        };
        return ResponseEntity.status(status).body(ChargeResponse.from(payment));
    }

    @Operation(summary = "Lister les paiements du client connecté")
    @GetMapping("/me")
    public List<PaymentResponse> myPayments(
            @Parameter(hidden = true) @RequestHeader(value = "X-User-Id", required = false) String devUserId,
            Authentication authentication) {
        return paymentService.listByCustomer(resolveCustomerId(authentication, devUserId)).stream()
                .map(PaymentResponse::from)
                .toList();
    }

    @Operation(summary = "Consulter le résultat d'un paiement", description = "Le propriétaire ou le rôle ADMIN.")
    @GetMapping("/{id}")
    public PaymentResponse get(
            @PathVariable UUID id,
            @Parameter(hidden = true) @RequestHeader(value = "X-User-Id", required = false) String devUserId,
            Authentication authentication) {
        return PaymentResponse.from(paymentService.get(
                id, resolveCustomerId(authentication, devUserId), isAdmin(authentication)));
    }

    @Operation(summary = "Consulter le paiement d'une réservation", description = "Le propriétaire ou le rôle ADMIN.")
    @GetMapping("/reservation/{reservationId}")
    public PaymentResponse getByReservation(
            @PathVariable UUID reservationId,
            @Parameter(hidden = true) @RequestHeader(value = "X-User-Id", required = false) String devUserId,
            Authentication authentication) {
        return PaymentResponse.from(paymentService.getByReservation(
                reservationId, resolveCustomerId(authentication, devUserId), isAdmin(authentication)));
    }

    // X-User-Id ne sert qu'en dev local, quand la sécurité est désactivée
    private String resolveCustomerId(Authentication authentication, String devUserId) {
        if (authentication != null && !"anonymousUser".equals(authentication.getName())) {
            return authentication.getName();
        }
        if (devUserId != null && !devUserId.isBlank()) {
            return devUserId.trim();
        }
        throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentification requise");
    }

    private boolean isAdmin(Authentication authentication) {
        return authentication != null && authentication.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .anyMatch("ROLE_ADMIN"::equals);
    }
}
