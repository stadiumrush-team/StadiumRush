package com.stadiumrush.payment.domain;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface PaymentRepository extends JpaRepository<Payment, UUID> {

    @Override
    @EntityGraph(attributePaths = "attempts")
    Optional<Payment> findById(UUID id);

    @EntityGraph(attributePaths = "attempts")
    Optional<Payment> findByReservationId(UUID reservationId);

    @EntityGraph(attributePaths = "attempts")
    List<Payment> findByCustomerIdOrderByCreatedAtDesc(String customerId);

    @EntityGraph(attributePaths = "attempts")
    List<Payment> findByStatusInOrderByCreatedAtDesc(Collection<PaymentStatus> statuses);

    @EntityGraph(attributePaths = "attempts")
    List<Payment> findByStatusInAndUpdatedAtBefore(Collection<PaymentStatus> statuses, Instant limit);

    List<Payment> findTop50ByStatusInAndEventPublishedAtIsNullOrderByUpdatedAt(Collection<PaymentStatus> statuses);

    // Sans toucher à @Version, pour ne pas faire échouer un remboursement simultané
    @Modifying
    @Transactional
    @Query("update Payment p set p.eventPublishedAt = :publishedAt where p.id = :id")
    void markEventPublished(UUID id, Instant publishedAt);
}
