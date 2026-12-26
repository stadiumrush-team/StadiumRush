package com.stadiumrush.payment.domain;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

// Un seul paiement par réservation (RG12) : une demande répétée retrouve toujours la même ligne
@Entity
@Table(name = "payments")
public class Payment {

    @Id
    private UUID id;

    @Column(nullable = false, unique = true)
    private UUID reservationId;

    @Column(nullable = false, unique = true)
    private String idempotencyKey;

    @Column(nullable = false, unique = true)
    private String reference;

    @Column(nullable = false)
    private String customerId;

    private Long matchId;
    private Long seatId;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal amount;

    @Column(nullable = false)
    private String currency;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private PaymentStatus status;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private SimulationScenario scenario;

    private String message;

    @Column(nullable = false)
    private Instant createdAt;

    @Column(nullable = false)
    private Instant updatedAt;

    // Vide tant que le résultat final n'a pas été publié sur Kafka
    private Instant eventPublishedAt;

    @Version
    private Long version;

    @OneToMany(mappedBy = "payment", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("attemptedAt")
    private List<PaymentAttempt> attempts = new ArrayList<>();

    protected Payment() {
    }

    public Payment(UUID reservationId, String idempotencyKey, String customerId, Long matchId, Long seatId,
                   BigDecimal amount, String currency) {
        this.id = UUID.randomUUID();
        this.reservationId = reservationId;
        this.idempotencyKey = idempotencyKey;
        this.reference = "PAY-" + id.toString().replace("-", "").substring(0, 12).toUpperCase();
        this.customerId = customerId;
        this.matchId = matchId;
        this.seatId = seatId;
        this.amount = amount;
        this.currency = currency;
        this.createdAt = Instant.now();
    }

    public PaymentAttempt startAttempt(SimulationScenario scenario) {
        this.scenario = scenario;
        PaymentStatus initial = scenario == SimulationScenario.SLOW ? PaymentStatus.TO_VERIFY : PaymentStatus.PENDING;
        PaymentAttempt attempt = new PaymentAttempt(this, initial);
        attempts.add(attempt);
        changeStatus(initial, scenario == SimulationScenario.SLOW ? "Paiement en cours de vérification" : null);
        return attempt;
    }

    // Enregistre la réponse de la banque. Une réponse à une tentative déjà close est ignorée.
    public boolean completeAttempt(UUID attemptId, PaymentStatus result, String message) {
        PaymentAttempt current = currentAttempt();
        if (!status.isInProgress() || !current.getId().equals(attemptId)) {
            return false;
        }
        current.complete(result);
        changeStatus(result, message);
        return true;
    }

    public void abandonAttempt(String message) {
        completeAttempt(currentAttempt().getId(), PaymentStatus.UNAVAILABLE, message);
    }

    public void markRefunded() {
        if (status != PaymentStatus.SUCCEEDED) {
            throw new IllegalStateException("Seul un paiement réussi peut être remboursé (statut : " + status + ")");
        }
        changeStatus(PaymentStatus.REFUNDED, "Paiement remboursé");
    }

    private PaymentAttempt currentAttempt() {
        return attempts.getLast();
    }

    private void changeStatus(PaymentStatus status, String message) {
        this.status = status;
        this.message = message;
        this.updatedAt = Instant.now();
    }

    public UUID getId() {
        return id;
    }

    public UUID getReservationId() {
        return reservationId;
    }

    public String getIdempotencyKey() {
        return idempotencyKey;
    }

    public String getReference() {
        return reference;
    }

    public String getCustomerId() {
        return customerId;
    }

    public Long getMatchId() {
        return matchId;
    }

    public Long getSeatId() {
        return seatId;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public String getCurrency() {
        return currency;
    }

    public PaymentStatus getStatus() {
        return status;
    }

    public SimulationScenario getScenario() {
        return scenario;
    }

    public String getMessage() {
        return message;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public Instant getEventPublishedAt() {
        return eventPublishedAt;
    }

    public List<PaymentAttempt> getAttempts() {
        return attempts;
    }
}
