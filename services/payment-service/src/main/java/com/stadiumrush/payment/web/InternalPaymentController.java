package com.stadiumrush.payment.web;

import java.math.BigDecimal;
import java.util.UUID;

import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.stadiumrush.payment.domain.Payment;
import com.stadiumrush.payment.domain.PaymentService;
import com.stadiumrush.payment.domain.PaymentStatus;

import io.swagger.v3.oas.annotations.Hidden;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

/** Called by Booking Service through OpenFeign. Not routed by the Gateway. */
@Hidden
@RestController
@RequestMapping("/internal/payments")
class InternalPaymentController {

    private final PaymentService service;

    InternalPaymentController(PaymentService service) {
        this.service = service;
    }

    record PaymentRequest(@NotNull UUID reservationId, @NotNull @Positive BigDecimal amount,
                          @NotBlank String idempotencyKey) {
    }

    record PaymentResult(UUID paymentId, UUID reservationId, PaymentStatus status) {
    }

    @PostMapping
    PaymentResult pay(@Valid @RequestBody PaymentRequest request) {
        Payment p = service.pay(request.reservationId(), request.amount(), request.idempotencyKey());
        return new PaymentResult(p.getId(), p.getReservationId(), p.getStatus());
    }
}
