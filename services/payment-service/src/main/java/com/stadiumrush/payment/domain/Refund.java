package com.stadiumrush.payment.domain;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import com.fasterxml.jackson.annotation.JsonIgnore;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.OneToOne;

@Entity
public class Refund {

    @Id
    private UUID id;
    @OneToOne(optional = false)
    @JsonIgnore
    private Payment payment;
    private BigDecimal amount;
    private String reason;
    private Instant refundedAt;

    protected Refund() {
    }

    Refund(Payment payment, BigDecimal amount, String reason) {
        this.id = UUID.randomUUID();
        this.payment = payment;
        this.amount = amount;
        this.reason = reason;
        this.refundedAt = Instant.now();
    }

    public UUID getId() { return id; }
    public UUID getPaymentId() { return payment.getId(); }
    public UUID getReservationId() { return payment.getReservationId(); }
    public BigDecimal getAmount() { return amount; }
    public String getReason() { return reason; }
    public Instant getRefundedAt() { return refundedAt; }
}
