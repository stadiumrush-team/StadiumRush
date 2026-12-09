package com.stadiumrush.booking.domain;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

public interface ReservationRepository extends JpaRepository<Reservation, UUID> {

    List<Reservation> findByClientIdOrderByCreatedAtDesc(String clientId);

    List<Reservation> findByMatchIdOrderByCreatedAtDesc(Long matchId);

    List<Reservation> findByMatchIdAndStatusOrderByCreatedAtDesc(Long matchId, ReservationStatus status);

    List<Reservation> findByStatusOrderByCreatedAtDesc(ReservationStatus status);

    List<Reservation> findByStatusAndExpiresAtBefore(ReservationStatus status, Instant now);
}
