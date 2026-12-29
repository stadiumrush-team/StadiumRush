package com.stadiumrush.notification.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PostLoad;
import jakarta.persistence.PostPersist;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;
import java.time.Instant;
import org.springframework.data.domain.Persistable;

@Entity
@Table(name = "confirmations")
public class Notification implements Persistable<String> {
    @Id
    @Column(name = "ticket_code", length = 150)
    private String ticketNumber;

    @Column(name = "user_id", nullable = false, length = 150, updatable = false)
    private String userId;

    @Column(nullable = false)
    private int attempts;

    @Column(name = "next_attempt", nullable = false)
    private Instant nextAttempt;

    @Column(name = "sent_at")
    private Instant sentAt;

    @Column(name = "last_error", length = 100)
    private String lastError;

    // A ticket already has an ID when it arrives. Insert it without overwriting an earlier delivery.
    @Transient
    private boolean newNotification = true;

    protected Notification() {
    }

    public Notification(String ticketNumber, String userId) {
        this.ticketNumber = ticketNumber;
        this.userId = userId;
        this.nextAttempt = Instant.now();
    }

    @Override
    public String getId() {
        return ticketNumber;
    }

    @Override
    public boolean isNew() {
        return newNotification;
    }

    @PostLoad
    @PostPersist
    private void markPersisted() {
        newNotification = false;
    }

    public String getTicketNumber() {
        return ticketNumber;
    }

    public String getUserId() {
        return userId;
    }

    public int getAttempts() {
        return attempts;
    }

    public Instant getNextAttempt() {
        return nextAttempt;
    }

    public Instant getSentAt() {
        return sentAt;
    }

    public String getLastError() {
        return lastError;
    }

    public DeliveryStatus getStatus() {
        if (sentAt != null) {
            return DeliveryStatus.SENT;
        }
        return attempts > 0 ? DeliveryStatus.FAILED : DeliveryStatus.PENDING;
    }

    public void setLastError(String lastError) {
        this.lastError = lastError;
    }

    public void scheduleRetry(Instant time) {
        attempts++;
        nextAttempt = time;
    }

    public void markSent() {
        sentAt = Instant.now();
    }
}
