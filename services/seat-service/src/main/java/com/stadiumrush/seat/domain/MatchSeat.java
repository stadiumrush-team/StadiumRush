package com.stadiumrush.seat.domain;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

import com.stadiumrush.common.web.ConflictException;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import jakarta.persistence.Version;

/**
 * One seat for one match (RG01). Concurrent locks are settled by optimistic locking on {@link #version} (RG02).
 */
@Entity
@Table(uniqueConstraints = @UniqueConstraint(columnNames = {"matchId", "sectionCode", "rowLabel", "number"}),
        indexes = @Index(columnList = "status, lockExpiresAt"))
public class MatchSeat {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private Long matchId;
    private String sectionCode;
    private String rowLabel;
    private int number;
    @Enumerated(EnumType.STRING)
    private SeatStatus status = SeatStatus.AVAILABLE;
    private UUID lockedByReservationId;
    private Instant lockExpiresAt;
    @Version
    private Long version;

    protected MatchSeat() {
    }

    public MatchSeat(Long matchId, String sectionCode, String rowLabel, int number) {
        this.matchId = matchId;
        this.sectionCode = sectionCode;
        this.rowLabel = rowLabel;
        this.number = number;
    }

    /** RG02, RG04: a seat can be locked if it is free, or if the previous lock has expired. */
    public void lock(UUID reservationId, Instant now, Duration duration) {
        if (status == SeatStatus.LOCKED && reservationId.equals(lockedByReservationId) && !isLockExpired(now)) {
            return; // same reservation asking again: idempotent
        }
        boolean free = status == SeatStatus.AVAILABLE || (status == SeatStatus.LOCKED && isLockExpired(now));
        if (!free) {
            throw new ConflictException("Cette place vient d'être prise");
        }
        status = SeatStatus.LOCKED;
        lockedByReservationId = reservationId;
        lockExpiresAt = now.plus(duration);
    }

    /** RG08, RG10: only the reservation holding a valid lock can buy the seat. */
    public void confirm(UUID reservationId, Instant now) {
        if (status == SeatStatus.SOLD && reservationId.equals(lockedByReservationId)) {
            return; // already confirmed by this reservation: idempotent
        }
        if (status != SeatStatus.LOCKED || !reservationId.equals(lockedByReservationId)) {
            throw new ConflictException("La réservation n'est plus propriétaire de la place");
        }
        if (isLockExpired(now)) {
            throw new ConflictException("Le blocage de la place a expiré");
        }
        status = SeatStatus.SOLD;
        lockExpiresAt = null;
    }

    /** Frees the seat if the reservation still holds it. Does nothing otherwise. */
    public boolean release(UUID reservationId) {
        if (status != SeatStatus.LOCKED || !reservationId.equals(lockedByReservationId)) {
            return false;
        }
        status = SeatStatus.AVAILABLE;
        lockedByReservationId = null;
        lockExpiresAt = null;
        return true;
    }

    public boolean isLockExpired(Instant now) {
        return status == SeatStatus.LOCKED && lockExpiresAt != null && lockExpiresAt.isBefore(now);
    }

    public String label() {
        return "Section " + sectionCode + ", rang " + rowLabel + ", place " + number;
    }

    public Long getId() { return id; }
    public Long getMatchId() { return matchId; }
    public String getSectionCode() { return sectionCode; }
    public String getRowLabel() { return rowLabel; }
    public int getNumber() { return number; }
    public SeatStatus getStatus() { return status; }
    public UUID getLockedByReservationId() { return lockedByReservationId; }
    public Instant getLockExpiresAt() { return lockExpiresAt; }
    public Long getVersion() { return version; }
}
