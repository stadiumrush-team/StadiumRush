package com.stadiumrush.match.domain;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;

@Entity
@Table(name = "matches")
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

    @ManyToOne(optional = false, fetch = FetchType.EAGER)
    private Stadium stadium;

    @OneToMany(mappedBy = "match", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.EAGER)
    private List<SectionPrice> prices = new ArrayList<>();

    protected Match() {
    }

    public Match(String homeTeam, String awayTeam, LocalDateTime kickoff, Stadium stadium) {
        this.homeTeam = homeTeam;
        this.awayTeam = awayTeam;
        this.kickoff = kickoff;
        this.stadium = stadium;
    }

    /** RG06: sales can only open once seats exist for the match. */
    public void openSales() {
        if (status == MatchStatus.FINISHED) {
            throw new IllegalStateException("Le match est terminé");
        }
        if (!seatsPrepared) {
            throw new IllegalStateException("Les places du match ne sont pas encore préparées");
        }
        if (prices.isEmpty()) {
            throw new IllegalStateException("Aucun tarif n'est défini pour ce match");
        }
        status = MatchStatus.SALES_OPEN;
    }

    /** RG07: closing sales does not cancel locks already granted (Seat Service keeps them). */
    public void closeSales() {
        if (status != MatchStatus.SALES_OPEN) {
            throw new IllegalStateException("Les ventes ne sont pas ouvertes");
        }
        status = MatchStatus.SALES_CLOSED;
    }

    public boolean isSalesOpen(Instant now) {
        if (status != MatchStatus.SALES_OPEN) {
            return false;
        }
        LocalDateTime local = LocalDateTime.ofInstant(now, ZoneId.systemDefault());
        boolean started = salesOpenAt == null || !local.isBefore(salesOpenAt);
        boolean notEnded = salesCloseAt == null || local.isBefore(salesCloseAt);
        return started && notEnded;
    }

    public void setSalesPeriod(LocalDateTime openAt, LocalDateTime closeAt) {
        if (openAt != null && closeAt != null && !closeAt.isAfter(openAt)) {
            throw new IllegalArgumentException("La fin des ventes doit suivre leur ouverture");
        }
        this.salesOpenAt = openAt;
        this.salesCloseAt = closeAt;
    }

    public void setPrice(Section section, BigDecimal price, String currency) {
        if (!section.getStadium().getId().equals(stadium.getId())) {
            throw new IllegalArgumentException("La section n'appartient pas au stade du match");
        }
        priceFor(section.getCode()).ifPresentOrElse(
                p -> p.update(price, currency),
                () -> prices.add(new SectionPrice(this, section, price, currency)));
    }

    public Optional<SectionPrice> priceFor(String sectionCode) {
        return prices.stream().filter(p -> p.getSection().getCode().equals(sectionCode)).findFirst();
    }

    /** Teams and kickoff can change at any time. The stadium is fixed once seats exist, to preserve sales. */
    public void update(String homeTeam, String awayTeam, LocalDateTime kickoff, Stadium newStadium) {
        this.homeTeam = homeTeam;
        this.awayTeam = awayTeam;
        this.kickoff = kickoff;
        if (newStadium != null && !newStadium.getId().equals(stadium.getId())) {
            if (seatsPrepared) {
                throw new IllegalStateException("Impossible de changer de stade : les places sont déjà préparées");
            }
            this.stadium = newStadium;
            prices.clear();
        }
    }

    public void markSeatsPrepared() {
        this.seatsPrepared = true;
    }

    public String label() {
        return homeTeam + " - " + awayTeam;
    }

    public Long getId() { return id; }
    public String getHomeTeam() { return homeTeam; }
    public String getAwayTeam() { return awayTeam; }
    public LocalDateTime getKickoff() { return kickoff; }
    public LocalDateTime getSalesOpenAt() { return salesOpenAt; }
    public LocalDateTime getSalesCloseAt() { return salesCloseAt; }
    public MatchStatus getStatus() { return status; }
    public boolean isSeatsPrepared() { return seatsPrepared; }
    public Stadium getStadium() { return stadium; }
    public List<SectionPrice> getPrices() { return prices; }

    /** Demo data only: sets the status without the business checks. */
    public void forceStatus(MatchStatus status) {
        this.status = status;
    }
}
