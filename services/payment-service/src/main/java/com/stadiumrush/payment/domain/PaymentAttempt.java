package com.stadiumrush.payment.domain;

import java.time.Instant;

import com.fasterxml.jackson.annotation.JsonIgnore;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;

@Entity
public class PaymentAttempt {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(optional = false)
    @JsonIgnore
    private Payment payment;
    private Instant attemptedAt;
    @Enumerated(EnumType.STRING)
    private PaymentStatus result;
    private long durationMs;

    protected PaymentAttempt() {
    }

    PaymentAttempt(Payment payment, PaymentStatus result, long durationMs) {
        this.payment = payment;
        this.attemptedAt = Instant.now();
        this.result = result;
        this.durationMs = durationMs;
    }

    public Long getId() { return id; }
    public Instant getAttemptedAt() { return attemptedAt; }
    public PaymentStatus getResult() { return result; }
    public long getDurationMs() { return durationMs; }
}
