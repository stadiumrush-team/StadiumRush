package com.stadiumrush.payment.domain;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OneToOne;
import jakarta.persistence.OrderBy;

@Entity
public class Payment {

    @Id
    private UUID id;
    private UUID reservationId;
    /** RG12: the same key always returns the same payment. */
    @Column(unique = true, nullable = false)
    private String idempotencyKey;
    private BigDecimal amount;
    @Enumerated(EnumType.STRING)
    private PaymentStatus status;
    @Enumerated(EnumType.STRING)
    private SimulationScenario scenario;
    private String reference;
    private Instant createdAt;

    @OneToMany(mappedBy = "payment", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.EAGER)
    @OrderBy("attemptedAt")
    private List<PaymentAttempt> attempts = new ArrayList<>();

    @OneToOne(mappedBy = "payment", cascade = CascadeType.ALL, fetch = FetchType.EAGER)
    private Refund refund;

    protected Payment() {
    }

    public Payment(UUID reservationId, String idempotencyKey, BigDecimal amount, SimulationScenario scenario) {
        this.id = UUID.randomUUID();
        this.reservationId = reservationId;
        this.idempotencyKey = idempotencyKey;
        this.amount = amount;
        this.scenario = scenario;
        this.status = PaymentStatus.PENDING;
        this.reference = "PAY-" + id.toString().substring(0, 8).toUpperCase();
        this.createdAt = Instant.now();
    }

    public void recordAttempt(PaymentStatus result, long durationMs) {
        attempts.add(new PaymentAttempt(this, result, durationMs));
        this.status = result;
    }

    /** RG09: simulated refund of a payment that arrived after the seat lock expired. */
    public Refund refund(String reason) {
        if (status != PaymentStatus.SUCCEEDED) {
            throw new IllegalStateException("Seul un paiement réussi peut être remboursé (état : " + status + ")");
        }
        this.refund = new Refund(this, amount, reason);
        this.status = PaymentStatus.REFUNDED;
        return refund;
    }

    public UUID getId() { return id; }
    public UUID getReservationId() { return reservationId; }
    public String getIdempotencyKey() { return idempotencyKey; }
    public BigDecimal getAmount() { return amount; }
    public PaymentStatus getStatus() { return status; }
    public SimulationScenario getScenario() { return scenario; }
    public String getReference() { return reference; }
    public Instant getCreatedAt() { return createdAt; }
    public List<PaymentAttempt> getAttempts() { return attempts; }
    public Refund getRefund() { return refund; }
}
