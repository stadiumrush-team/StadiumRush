package com.stadiumrush.seat.domain;

import org.springframework.beans.factory.annotation.Value;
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
import java.util.UUID;

@Service
@Transactional
public class SeatService {

    private final MatchSeatRepository matchSeatRepository;
    private final long lockMinutes;

    public SeatService(MatchSeatRepository matchSeatRepository,
                       @Value("${seat.lock-minutes:5}") long lockMinutes) {
        this.matchSeatRepository = matchSeatRepository;
        this.lockMinutes = lockMinutes;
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

    // Consulter une place
    @Transactional(readOnly = true)
    public MatchSeat getSeat(Long seatId) {
        return matchSeatRepository.findById(seatId)
                .orElseThrow(() -> new IllegalArgumentException("Place introuvable : " + seatId));
    }

    // Bloquer une place pour une réservation pendant 5 minutes
    // Possible si la place est disponible ou si l'ancien blocage a expiré
    public MatchSeat lockSeat(Long seatId, Long matchId, UUID reservationId) {
        MatchSeat seat = getSeat(seatId);
        if (!seat.getMatchId().equals(matchId)) {
            throw new IllegalArgumentException("La place " + seatId + " n'appartient pas au match " + matchId);
        }
        LocalDateTime now = LocalDateTime.now();
        boolean sameReservation = seat.getStatus() == SeatStatus.LOCKED
                && reservationId.equals(seat.getReservationId()) && !seat.isLockExpired(now);
        if (sameReservation) {
            return seat; // la même réservation redemande : rien à changer
        }
        if (seat.statusAt(now) != SeatStatus.AVAILABLE) {
            throw new IllegalStateException("Place indisponible : " + seat.getLabel());
        }
        seat.setStatus(SeatStatus.LOCKED);
        seat.setReservationId(reservationId);
        seat.setLockExpiresAt(now.plusMinutes(lockMinutes));
        // On écrit tout de suite : si une autre réservation a bloqué la place en même temps, @Version fait échouer celle-ci
        return matchSeatRepository.saveAndFlush(seat);
    }

    // Confirmer l'achat d'une place : seule la réservation qui détient un blocage encore valide peut le faire
    public MatchSeat confirmSeat(Long seatId, UUID reservationId) {
        MatchSeat seat = getSeat(seatId);
        if (seat.getStatus() == SeatStatus.SOLD && reservationId.equals(seat.getReservationId())) {
            return seat; // déjà confirmée par cette réservation
        }
        if (seat.getStatus() != SeatStatus.LOCKED || !reservationId.equals(seat.getReservationId())) {
            throw new IllegalStateException("La place n'est pas bloquée par cette réservation : " + seat.getLabel());
        }
        if (seat.isLockExpired(LocalDateTime.now())) {
            throw new IllegalStateException("Le blocage de la place a expiré : " + seat.getLabel());
        }
        seat.setStatus(SeatStatus.SOLD);
        seat.setLockExpiresAt(null);
        return matchSeatRepository.saveAndFlush(seat);
    }

    // Libérer une place bloquée par une réservation (annulation, paiement refusé...)
    // Si la place n'est plus bloquée par cette réservation, on ne change rien
    public MatchSeat releaseSeat(Long seatId, UUID reservationId) {
        MatchSeat seat = getSeat(seatId);
        if (seat.getStatus() == SeatStatus.LOCKED && reservationId.equals(seat.getReservationId())) {
            free(seat);
            matchSeatRepository.saveAndFlush(seat);
        }
        return seat;
    }

    // RG05 : remettre en AVAILABLE les places dont le blocage a expiré.
    // Renvoie les places libérées avec la réservation qui les bloquait.
    public List<ReleasedSeat> releaseExpiredLocks() {
        List<MatchSeat> expired = matchSeatRepository
                .findByStatusAndLockExpiresAtLessThanEqual(SeatStatus.LOCKED, LocalDateTime.now());
        List<ReleasedSeat> released = new ArrayList<>();
        for (MatchSeat seat : expired) {
            released.add(new ReleasedSeat(seat, seat.getReservationId()));
            free(seat);
        }
        matchSeatRepository.saveAll(expired);
        return released;
    }

    // Une place libérée et la réservation qui la bloquait
    public record ReleasedSeat(MatchSeat seat, UUID reservationId) {
    }

    private static void free(MatchSeat seat) {
        seat.setStatus(SeatStatus.AVAILABLE);
        seat.setReservationId(null);
        seat.setLockExpiresAt(null);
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
