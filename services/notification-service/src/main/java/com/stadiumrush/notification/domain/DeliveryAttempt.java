package com.stadiumrush.notification.domain;

import java.time.Instant;

import com.fasterxml.jackson.annotation.JsonIgnore;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;

@Entity
public class DeliveryAttempt {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(optional = false)
    @JsonIgnore
    private Notification notification;
    private Instant attemptedAt;
    private boolean success;
    private String errorMessage;

    protected DeliveryAttempt() {
    }

    DeliveryAttempt(Notification notification, boolean success, String errorMessage) {
        this.notification = notification;
        this.attemptedAt = Instant.now();
        this.success = success;
        this.errorMessage = errorMessage == null ? null
                : errorMessage.substring(0, Math.min(errorMessage.length(), 255));
    }

    public Long getId() { return id; }
    public Instant getAttemptedAt() { return attemptedAt; }
    public boolean isSuccess() { return success; }
    public String getErrorMessage() { return errorMessage; }
}
