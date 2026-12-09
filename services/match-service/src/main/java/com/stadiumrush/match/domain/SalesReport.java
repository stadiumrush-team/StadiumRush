package com.stadiumrush.match.domain;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;

@Entity
public class SalesReport {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(optional = false)
    private Match match;
    private LocalDateTime generatedAt;
    private LocalDateTime periodStart;
    private LocalDateTime periodEnd;
    private int soldCount;
    private BigDecimal confirmedRevenue;
    private int pendingPayments;
    private int cancelledPayments;

    protected SalesReport() {
    }

    public SalesReport(Match match, LocalDateTime generatedAt, LocalDateTime periodStart, LocalDateTime periodEnd,
                       int soldCount, BigDecimal confirmedRevenue, int pendingPayments, int cancelledPayments) {
        this.match = match;
        this.generatedAt = generatedAt;
        this.periodStart = periodStart;
        this.periodEnd = periodEnd;
        this.soldCount = soldCount;
        this.confirmedRevenue = confirmedRevenue;
        this.pendingPayments = pendingPayments;
        this.cancelledPayments = cancelledPayments;
    }

    public Long getId() { return id; }
    public Long getMatchId() { return match.getId(); }
    public LocalDateTime getGeneratedAt() { return generatedAt; }
    public LocalDateTime getPeriodStart() { return periodStart; }
    public LocalDateTime getPeriodEnd() { return periodEnd; }
    public int getSoldCount() { return soldCount; }
    public BigDecimal getConfirmedRevenue() { return confirmedRevenue; }
    public int getPendingPayments() { return pendingPayments; }
    public int getCancelledPayments() { return cancelledPayments; }
}
