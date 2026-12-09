package com.stadiumrush.ticket.domain;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

public interface TicketRepository extends JpaRepository<Ticket, UUID> {

    Optional<Ticket> findByReservationId(UUID reservationId);

    List<Ticket> findByClientIdOrderByIssuedAtDesc(String clientId);

    List<Ticket> findByMatchIdOrderByIssuedAtDesc(Long matchId);

    List<Ticket> findAllByOrderByIssuedAtDesc();
}
