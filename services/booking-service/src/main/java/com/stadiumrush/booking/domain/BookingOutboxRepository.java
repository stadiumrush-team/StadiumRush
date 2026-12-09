package com.stadiumrush.booking.domain;

import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

public interface BookingOutboxRepository extends JpaRepository<BookingOutboxEvent, UUID> {
    List<BookingOutboxEvent> findTop100ByPublishedAtIsNullOrderByCreatedAt();
}
