package com.stadiumrush.seat.domain;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
@Transactional
public class SeatService {

    private final MatchSeatRepository matchSeatRepository;

    public SeatService(MatchSeatRepository matchSeatRepository) {
        this.matchSeatRepository = matchSeatRepository;
    }

    // Préparer les places d'un match : pour chaque section, rowCount rangs (A, B, C...) de seatsPerRow places
    public List<MatchSeat> prepareSeats(Long matchId, List<SectionLayout> sections) {
        if (matchSeatRepository.existsByMatchId(matchId)) {
            throw new IllegalStateException("Les places du match " + matchId + " sont déjà préparées");
        }
        Set<String> codes = new HashSet<>();
        List<MatchSeat> seats = new ArrayList<>();
        for (SectionLayout section : sections) {
            if (!codes.add(section.code())) {
                throw new IllegalStateException("Section en double : " + section.code());
            }
            for (int row = 0; row < section.rowCount(); row++) {
                for (int number = 1; number <= section.seatsPerRow(); number++) {
                    MatchSeat seat = new MatchSeat();
                    seat.setMatchId(matchId);
                    seat.setSectionCode(section.code());
                    seat.setRowLabel(rowLabel(row));
                    seat.setSeatNumber(number);
                    seats.add(seat);
                }
            }
        }
        return matchSeatRepository.saveAll(seats);
    }

    // Consulter le plan d'un match : toutes ses places triées par section, rang et numéro
    @Transactional(readOnly = true)
    public List<MatchSeat> getPlan(Long matchId) {
        List<MatchSeat> seats = matchSeatRepository.findByMatchIdOrderBySectionCodeAscRowLabelAscSeatNumberAsc(matchId);
        if (seats.isEmpty()) {
            throw new IllegalArgumentException("Aucune place préparée pour le match " + matchId);
        }
        return seats;
    }

    // Consulter l'occupation d'un match : places disponibles, bloquées et vendues, au total et par section
    @Transactional(readOnly = true)
    public Occupancy getOccupancy(Long matchId) {
        LocalDateTime now = LocalDateTime.now();
        Map<SeatStatus, Long> total = emptyCounts();
        Map<String, Map<SeatStatus, Long>> bySection = new LinkedHashMap<>();
        for (MatchSeat seat : getPlan(matchId)) {
            SeatStatus status = seat.statusAt(now);
            total.merge(status, 1L, Long::sum);
            bySection.computeIfAbsent(seat.getSectionCode(), code -> emptyCounts()).merge(status, 1L, Long::sum);
        }
        return new Occupancy(total, bySection);
    }

    private static Map<SeatStatus, Long> emptyCounts() {
        Map<SeatStatus, Long> counts = new EnumMap<>(SeatStatus.class);
        for (SeatStatus status : SeatStatus.values()) {
            counts.put(status, 0L);
        }
        return counts;
    }

    // Vérifier si les places d'un match sont déjà préparées
    @Transactional(readOnly = true)
    public boolean isPrepared(Long matchId) {
        return matchSeatRepository.existsByMatchId(matchId);
    }

    // Rang 0 → A, 25 → Z, 26 → AA, 27 → AB...
    static String rowLabel(int index) {
        StringBuilder label = new StringBuilder();
        int n = index;
        do {
            label.insert(0, (char) ('A' + n % 26));
            n = n / 26 - 1;
        } while (n >= 0);
        return label.toString();
    }

    // Nombre de places par état, au total et par section
    public record Occupancy(Map<SeatStatus, Long> total, Map<String, Map<SeatStatus, Long>> bySection) {
    }

    // Une section du stade : son code, son nombre de rangs et de places par rang
    public record SectionLayout(String code, int rowCount, int seatsPerRow) {
    }
}
