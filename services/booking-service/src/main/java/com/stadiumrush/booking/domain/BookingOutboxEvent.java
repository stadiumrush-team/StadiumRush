package com.stadiumrush.booking.domain;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;

/**
 * Transactional outbox: the event is saved in the same transaction as the reservation change,
 * then {@code OutboxPublisher} sends it to Kafka. An event is never lost if Kafka is down.
 */
@Entity
@Table(indexes = @Index(columnList = "publishedAt"))
public class BookingOutboxEvent {

    @Id
    private UUID id;
    private UUID aggregateId;
    /** Simple class name of the event, for example BookingConfirmed. */
    private String eventType;
    @Column(columnDefinition = "text")
    private String payload;
    private Instant createdAt;
    private Instant publishedAt;

    protected BookingOutboxEvent() {
    }

    public BookingOutboxEvent(UUID id, UUID aggregateId, String eventType, String payload) {
        this.id = id;
        this.aggregateId = aggregateId;
        this.eventType = eventType;
        this.payload = payload;
        this.createdAt = Instant.now();
    }

    public void markPublished() {
        this.publishedAt = Instant.now();
    }

    public UUID getId() { return id; }
    public UUID getAggregateId() { return aggregateId; }
    public String getEventType() { return eventType; }
    public String getPayload() { return payload; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getPublishedAt() { return publishedAt; }
}
