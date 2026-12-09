package com.stadiumrush.booking.client;

import java.math.BigDecimal;
import java.util.UUID;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

@FeignClient(name = "payment-service")
public interface PaymentClient {

    @PostMapping("/internal/payments")
    PaymentResult pay(@RequestBody PaymentRequest request);

    record PaymentRequest(UUID reservationId, BigDecimal amount, String idempotencyKey) {
    }

    /** status: PENDING, SUCCEEDED, REFUSED, TO_VERIFY or REFUNDED. */
    record PaymentResult(UUID paymentId, UUID reservationId, String status) {
    }
}
