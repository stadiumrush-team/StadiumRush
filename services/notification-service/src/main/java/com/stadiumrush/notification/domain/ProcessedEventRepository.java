package com.stadiumrush.notification.domain;

import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

public interface ProcessedEventRepository extends JpaRepository<ProcessedEvent, UUID> {

    /** Records the event and returns true the first time, false if it was already handled. */
    default boolean markProcessed(UUID eventId, String consumer) {
        if (existsById(eventId)) {
            return false;
        }
        save(new ProcessedEvent(eventId, consumer));
        return true;
    }
}
