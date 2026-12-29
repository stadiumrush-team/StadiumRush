package com.stadiumrush.notification.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import java.time.Instant;

// One row per attempt. An empty error means the mail server accepted the email.
@Entity
@Table(name = "delivery_attempts", indexes = @Index(name = "delivery_attempts_ticket", columnList = "ticket_code"))
public class DeliveryAttempt {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "ticket_code", nullable = false, length = 150)
    private String ticketNumber;

    @Column(name = "attempted_at", nullable = false)
    private Instant attemptedAt;

    @Column(length = 100)
    private String error;

    protected DeliveryAttempt() {
    }

    public DeliveryAttempt(String ticketNumber, String error) {
        this.ticketNumber = ticketNumber;
        this.error = error;
        this.attemptedAt = Instant.now();
    }

    public Instant getAttemptedAt() {
        return attemptedAt;
    }

    public String getError() {
        return error;
    }
}
