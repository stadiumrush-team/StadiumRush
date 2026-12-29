package com.stadiumrush.match.domain;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import org.hibernate.annotations.DynamicUpdate;

import java.time.LocalDateTime;

@Entity
@Table(name = "matches")
// N'écrit que les colonnes modifiées : seatsPrepared est mis à jour en parallèle par Kafka
@DynamicUpdate
public class Match {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String homeTeam;
    private String awayTeam;
    private LocalDateTime kickoff;
    private LocalDateTime salesOpenAt;
    private LocalDateTime salesCloseAt;

    @Enumerated(EnumType.STRING)
    private MatchStatus status = MatchStatus.DRAFT;

    private boolean seatsPrepared;

    @ManyToOne
    private Stadium stadium;

    public void openSales() {
        // Des ventes fermées peuvent être rouvertes : l'administrateur les ouvre et les ferme à la main (F02)
        if (status != MatchStatus.DRAFT && status != MatchStatus.SALES_CLOSED) {
            throw new IllegalStateException("Les ventes de ce match ne peuvent pas être ouvertes (statut : " + status + ")");
        }
        status = MatchStatus.SALES_OPEN;
    }

    public void closeSales() {
        if (status != MatchStatus.SALES_OPEN) {
            throw new IllegalStateException("Les ventes ne sont pas ouvertes");
        }
        status = MatchStatus.SALES_CLOSED;
    }

    public boolean isSalesOpen(LocalDateTime now) {
        return status == MatchStatus.SALES_OPEN
                && salesOpenAt != null && salesCloseAt != null
                && !now.isBefore(salesOpenAt)
                && now.isBefore(salesCloseAt);
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getHomeTeam() {
        return homeTeam;
    }

    public void setHomeTeam(String homeTeam) {
        this.homeTeam = homeTeam;
    }

    public String getAwayTeam() {
        return awayTeam;
    }

    public void setAwayTeam(String awayTeam) {
        this.awayTeam = awayTeam;
    }

    public LocalDateTime getKickoff() {
        return kickoff;
    }

    public void setKickoff(LocalDateTime kickoff) {
        this.kickoff = kickoff;
    }

    public LocalDateTime getSalesOpenAt() {
        return salesOpenAt;
    }

    public void setSalesOpenAt(LocalDateTime salesOpenAt) {
        this.salesOpenAt = salesOpenAt;
    }

    public LocalDateTime getSalesCloseAt() {
        return salesCloseAt;
    }

    public void setSalesCloseAt(LocalDateTime salesCloseAt) {
        this.salesCloseAt = salesCloseAt;
    }

    public MatchStatus getStatus() {
        return status;
    }

    public boolean isSeatsPrepared() {
        return seatsPrepared;
    }

    public void setSeatsPrepared(boolean seatsPrepared) {
        this.seatsPrepared = seatsPrepared;
    }

    public Stadium getStadium() {
        return stadium;
    }

    public void setStadium(Stadium stadium) {
        this.stadium = stadium;
    }
}