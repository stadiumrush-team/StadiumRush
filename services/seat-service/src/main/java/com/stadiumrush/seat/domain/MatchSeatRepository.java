package com.stadiumrush.seat.domain;

import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.List;

public interface MatchSeatRepository extends JpaRepository<MatchSeat, Long> {

    // Plan d'un match, trié par section, rang puis numéro
    List<MatchSeat> findByMatchIdOrderBySectionCodeAscRowLabelAscSeatNumberAsc(Long matchId);

    boolean existsByMatchId(Long matchId);

    // Places bloquées dont le blocage a expiré
    List<MatchSeat> findByStatusAndLockExpiresAtLessThanEqual(SeatStatus status, LocalDateTime now);
}
