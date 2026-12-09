package com.stadiumrush.notification.domain;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import com.fasterxml.jackson.annotation.JsonIgnore;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;

@Entity
public class Notification {

    @Id
    private UUID id;
    private String recipientEmail;
    private String subject;
    @Column(columnDefinition = "text")
    private String body;
    @Column(unique = true)
    private UUID ticketId;
    @Enumerated(EnumType.STRING)
    private NotificationStatus status;
    private Instant createdAt;

    @OneToMany(mappedBy = "notification", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.EAGER)
    @OrderBy("attemptedAt")
    @JsonIgnore
    private List<DeliveryAttempt> attempts = new ArrayList<>();

    protected Notification() {
    }

    public Notification(String recipientEmail, String subject, String body, UUID ticketId) {
        this.id = UUID.randomUUID();
        this.recipientEmail = recipientEmail;
        this.subject = subject;
        this.body = body;
        this.ticketId = ticketId;
        this.status = NotificationStatus.PENDING;
        this.createdAt = Instant.now();
    }

    public void recordAttempt(boolean success, String errorMessage) {
        attempts.add(new DeliveryAttempt(this, success, errorMessage));
        status = success ? NotificationStatus.SENT : NotificationStatus.FAILED;
    }

    public int getAttemptCount() {
        return attempts.size();
    }

    public UUID getId() { return id; }
    public String getRecipientEmail() { return recipientEmail; }
    public String getSubject() { return subject; }
    public String getBody() { return body; }
    public UUID getTicketId() { return ticketId; }
    public NotificationStatus getStatus() { return status; }
    public Instant getCreatedAt() { return createdAt; }
    public List<DeliveryAttempt> getAttempts() { return attempts; }
}
