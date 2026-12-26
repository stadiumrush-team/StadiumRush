package com.stadiumrush.payment.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

// Un appel à la banque simulée
@Entity
@Table(name = "payment_attempts")
public class PaymentAttempt {

    @Id
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Payment payment;

    @Column(nullable = false)
    private Instant attemptedAt;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private PaymentStatus result;

    // Vide tant que la banque n'a pas répondu
    private Long durationMs;

    protected PaymentAttempt() {
    }

    PaymentAttempt(Payment payment, PaymentStatus initial) {
        this.id = UUID.randomUUID();
        this.payment = payment;
        this.attemptedAt = Instant.now();
        this.result = initial;
    }

    void complete(PaymentStatus result) {
        this.result = result;
        this.durationMs = Duration.between(attemptedAt, Instant.now()).toMillis();
    }

    public UUID getId() {
        return id;
    }

    public Instant getAttemptedAt() {
        return attemptedAt;
    }

    public PaymentStatus getResult() {
        return result;
    }

    public Long getDurationMs() {
        return durationMs;
    }
}
