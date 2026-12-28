package com.stadiumrush.match.domain;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

public interface SalesReportRepository extends JpaRepository<SalesReport, Long> {

    // Les rapports d'un match, du plus récent au plus ancien
    List<SalesReport> findByMatchIdOrderByGeneratedAtDesc(Long matchId);
}