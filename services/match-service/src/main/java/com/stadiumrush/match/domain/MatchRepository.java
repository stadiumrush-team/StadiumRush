package com.stadiumrush.match.domain;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface MatchRepository extends JpaRepository<Match, Long> {

    List<Match> findByStatusNot(MatchStatus status);

    // Tous les matchs, brouillons compris, pour l'administrateur
    List<Match> findAllByOrderByKickoffAsc();

    // Ne touche que cette colonne : une modification du match au même moment n'est pas écrasée
    @Modifying
    @Query("update Match m set m.seatsPrepared = true where m.id = :id")
    int markSeatsPrepared(Long id);
}