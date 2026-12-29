package com.stadiumrush.booking.domain;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface BookingRepository extends JpaRepository<Booking, UUID> {

    List<Booking> findByCustomerIdOrderByCreatedAtDesc(String customerId);

    List<Booking> findByMatchId(Long matchId);

    // Nombre de réservations et montant, par match et par état
    @Query("select b.matchId as matchId, b.status as status, count(b) as count, sum(b.amount) as amount "
            + "from Booking b group by b.matchId, b.status")
    List<StatusTotal> totalsByMatchAndStatus();

    interface StatusTotal {
        Long getMatchId();

        BookingStatus getStatus();

        long getCount();

        BigDecimal getAmount();
    }

    Optional<Booking> findByIdempotencyKey(String idempotencyKey);

    // Verrouille la ligne : deux changements d'état de la même réservation passent l'un après l'autre
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select b from Booking b where b.id = :id")
    Optional<Booking> findByIdForUpdate(UUID id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    List<Booking> findByStatusAndLockExpiresAtLessThanEqual(BookingStatus status, LocalDateTime cutoff);
}
