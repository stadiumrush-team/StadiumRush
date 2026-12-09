package com.stadiumrush.match.domain;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

public interface MatchRepository extends JpaRepository<Match, Long> {
    List<Match> findByStatusNotOrderByKickoff(MatchStatus status);

    List<Match> findAllByOrderByKickoff();
}
