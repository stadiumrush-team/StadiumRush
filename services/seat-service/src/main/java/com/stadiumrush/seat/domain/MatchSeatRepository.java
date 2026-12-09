package com.stadiumrush.seat.domain;

import java.time.Instant;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface MatchSeatRepository extends JpaRepository<MatchSeat, Long> {

    List<MatchSeat> findByMatchIdOrderBySectionCodeAscRowLabelAscNumberAsc(Long matchId);

    long countByMatchId(Long matchId);

    List<MatchSeat> findByStatusAndLockExpiresAtBefore(SeatStatus status, Instant now);

    @Query("select s.sectionCode, s.status, count(s) from MatchSeat s where s.matchId = :matchId "
            + "group by s.sectionCode, s.status order by s.sectionCode")
    List<Object[]> countBySectionAndStatus(Long matchId);
}
