package com.stadiumrush.booking.domain;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

/** One reservation is one seat for one match. The amount is set by the backend (RG11). */
@Entity
@Table(indexes = {@Index(columnList = "clientId"), @Index(columnList = "matchId, status")})
public class Reservation {

    @Id
    private UUID id;
    private String clientId;
    /** Not in the class diagram: needed to send the confirmation email. Read from the Keycloak JWT. */
    private String clientEmail;
    private Long matchId;
    private Long seatId;
    private BigDecimal amount;
    @Enumerated(EnumType.STRING)
    private ReservationStatus status;
    private Instant expiresAt;
    private UUID paymentId;
    private Instant createdAt;
    private Instant updatedAt;
    /** A stale copy can never overwrite a newer state (for example CONFIRMED set by the Kafka listener). */
    @Version
    private Long version;

    protected Reservation() {
    }

    public Reservation(String clientId, String clientEmail, Long matchId, Long seatId, BigDecimal amount) {
        this.id = UUID.randomUUID();
        this.clientId = clientId;
        this.clientEmail = clientEmail;
        this.matchId = matchId;
        this.seatId = seatId;
        this.amount = amount;
        this.status = ReservationStatus.PENDING;
    }

    public void markLocked(Instant expiresAt) {
        require(ReservationStatus.PENDING);
        this.status = ReservationStatus.LOCKED;
        this.expiresAt = expiresAt;
    }

    public void markPaymentPending() {
        require(ReservationStatus.LOCKED, ReservationStatus.PAYMENT_PENDING);
        this.status = ReservationStatus.PAYMENT_PENDING;
    }

    public void confirm() {
        require(ReservationStatus.LOCKED, ReservationStatus.PAYMENT_PENDING);
        this.status = ReservationStatus.CONFIRMED;
    }

    public void fail() {
        require(ReservationStatus.PENDING, ReservationStatus.LOCKED, ReservationStatus.PAYMENT_PENDING);
        this.status = ReservationStatus.FAILED;
    }

    public void expire() {
        require(ReservationStatus.PENDING, ReservationStatus.LOCKED, ReservationStatus.PAYMENT_PENDING);
        this.status = ReservationStatus.EXPIRED;
    }

    public boolean isLockValid(Instant now) {
        return expiresAt != null && expiresAt.isAfter(now);
    }

    public boolean isFinal() {
        return status == ReservationStatus.CONFIRMED || status == ReservationStatus.FAILED
                || status == ReservationStatus.EXPIRED;
    }

    public void setPaymentId(UUID paymentId) {
        this.paymentId = paymentId;
    }

    private void require(ReservationStatus... allowed) {
        for (ReservationStatus s : allowed) {
            if (status == s) {
                return;
            }
        }
        throw new IllegalStateException("Opération impossible : la réservation est " + status);
    }

    @PrePersist
    @PreUpdate
    void touch() {
        Instant now = Instant.now();
        if (createdAt == null) {
            createdAt = now;
        }
        updatedAt = now;
    }

    public UUID getId() { return id; }
    public String getClientId() { return clientId; }
    public String getClientEmail() { return clientEmail; }
    public Long getMatchId() { return matchId; }
    public Long getSeatId() { return seatId; }
    public BigDecimal getAmount() { return amount; }
    public ReservationStatus getStatus() { return status; }
    public Instant getExpiresAt() { return expiresAt; }
    public UUID getPaymentId() { return paymentId; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
