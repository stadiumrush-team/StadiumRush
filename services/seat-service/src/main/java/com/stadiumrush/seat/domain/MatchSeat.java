package com.stadiumrush.seat.domain;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import jakarta.persistence.Version;

import java.time.LocalDateTime;
import java.util.UUID;

// Une place numérotée pour un match donné
// Une même place ne peut exister qu'une seule fois par match
@Entity
@Table(uniqueConstraints = @UniqueConstraint(
        columnNames = {"matchId", "sectionCode", "rowLabel", "seatNumber"}))
public class MatchSeat {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long matchId;
    private String sectionCode;
    private String rowLabel;
    private int seatNumber;

    @Enumerated(EnumType.STRING)
    private SeatStatus status = SeatStatus.AVAILABLE;

    // Réservation qui bloque ou qui a acheté la place
    private UUID reservationId;

    // Fin du blocage (5 minutes après le lock)
    private LocalDateTime lockExpiresAt;

    // Verrou optimiste : si deux clients bloquent la même place en même temps, le second échoue
    @Version
    private Long version;

    // La place est bloquée mais son blocage a expiré
    public boolean isLockExpired(LocalDateTime now) {
        return status == SeatStatus.LOCKED && lockExpiresAt != null && !lockExpiresAt.isAfter(now);
    }

    // État tel que le client doit le voir : un blocage expiré compte comme disponible
    public SeatStatus statusAt(LocalDateTime now) {
        return isLockExpired(now) ? SeatStatus.AVAILABLE : status;
    }

    public String getLabel() {
        return "Section " + sectionCode + ", rang " + rowLabel + ", place " + seatNumber;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getMatchId() {
        return matchId;
    }

    public void setMatchId(Long matchId) {
        this.matchId = matchId;
    }

    public String getSectionCode() {
        return sectionCode;
    }

    public void setSectionCode(String sectionCode) {
        this.sectionCode = sectionCode;
    }

    public String getRowLabel() {
        return rowLabel;
    }

    public void setRowLabel(String rowLabel) {
        this.rowLabel = rowLabel;
    }

    public int getSeatNumber() {
        return seatNumber;
    }

    public void setSeatNumber(int seatNumber) {
        this.seatNumber = seatNumber;
    }

    public SeatStatus getStatus() {
        return status;
    }

    public void setStatus(SeatStatus status) {
        this.status = status;
    }

    public UUID getReservationId() {
        return reservationId;
    }

    public void setReservationId(UUID reservationId) {
        this.reservationId = reservationId;
    }

    public LocalDateTime getLockExpiresAt() {
        return lockExpiresAt;
    }

    public void setLockExpiresAt(LocalDateTime lockExpiresAt) {
        this.lockExpiresAt = lockExpiresAt;
    }

    public Long getVersion() {
        return version;
    }
}
