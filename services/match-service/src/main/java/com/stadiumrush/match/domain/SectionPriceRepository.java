package com.stadiumrush.match.domain;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface SectionPriceRepository extends JpaRepository<SectionPrice, Long> {

    List<SectionPrice> findByMatchId(Long matchId);

    Optional<SectionPrice> findByMatchIdAndSectionId(Long matchId, Long sectionId);
}