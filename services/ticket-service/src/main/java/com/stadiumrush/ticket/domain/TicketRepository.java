package com.stadiumrush.ticket.domain;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface TicketRepository extends JpaRepository<Ticket, UUID> {

    Optional<Ticket> findByReservationId(UUID reservationId);

    boolean existsByReservationId(UUID reservationId);

    List<Ticket> findByUserIdOrderByIssuedAtDesc(String userId);

    List<Ticket> findByMatchIdOrderByIssuedAtDesc(Long matchId);

    Optional<Ticket> findByQrCodeOrTicketCode(String qrCode, String ticketCode);
}
