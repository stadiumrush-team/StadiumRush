package com.stadiumrush.match.web;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import com.stadiumrush.match.domain.SalesReport;

// Ce que l'API renvoie pour un rapport de ventes
public record SalesReportResponse(
        Long id,
        Long matchId,
        LocalDateTime generatedAt,
        LocalDateTime periodStart,
        LocalDateTime periodEnd,
        int soldCount,
        BigDecimal confirmedRevenue,
        int pendingPayments,
        int cancelledPayments) {

    public static SalesReportResponse from(SalesReport report) {
        return new SalesReportResponse(
                report.getId(),
                report.getMatch().getId(),
                report.getGeneratedAt(),
                report.getPeriodStart(),
                report.getPeriodEnd(),
                report.getSoldCount(),
                report.getConfirmedRevenue(),
                report.getPendingPayments(),
                report.getCancelledPayments());
    }
}