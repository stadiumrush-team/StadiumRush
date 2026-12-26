package com.stadiumrush.payment.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

// Remboursement simulé (RG09) : au plus un par paiement
@Entity
@Table(name = "refunds")
public class Refund {

    @Id
    private UUID id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "payment_id", nullable = false, unique = true)
    private Payment payment;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal amount;

    private String reason;

    @Column(nullable = false)
    private Instant refundedAt;

    protected Refund() {
    }

    // Le montant remboursé est toujours celui qui a été débité
    public Refund(Payment payment, String reason) {
        this.id = UUID.randomUUID();
        this.payment = payment;
        this.amount = payment.getAmount();
        this.reason = reason;
        this.refundedAt = Instant.now();
    }

    public UUID getId() {
        return id;
    }

    public Payment getPayment() {
        return payment;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public String getReason() {
        return reason;
    }

    public Instant getRefundedAt() {
        return refundedAt;
    }
}
