package com.stadiumrush.booking.domain;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cloud.client.circuitbreaker.CircuitBreakerFactory;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.stadiumrush.booking.client.MatchClient;
import com.stadiumrush.booking.client.PaymentClient;
import com.stadiumrush.booking.client.SeatClient;
import com.stadiumrush.common.security.CurrentUser;
import com.stadiumrush.common.web.ConflictException;
import com.stadiumrush.common.web.NotFoundException;

import feign.FeignException;

/**
 * The booking workflow of sequences 1 and 2: lock the seat, pay, then confirm once Kafka says the payment succeeded.
 * Remote calls are made outside database transactions; each save commits on its own.
 */
@Service
public class BookingService {

    private static final Logger log = LoggerFactory.getLogger(BookingService.class);

    private final ReservationRepository reservations;
    private final BookingEventFactory events;
    private final SeatClient seats;
    private final MatchClient matches;
    private final PaymentClient payments;
    private final CircuitBreakerFactory<?, ?> circuitBreakers;

    BookingService(ReservationRepository reservations, BookingEventFactory events, SeatClient seats,
                   MatchClient matches, PaymentClient payments, CircuitBreakerFactory<?, ?> circuitBreakers) {
        this.reservations = reservations;
        this.events = events;
        this.seats = seats;
        this.matches = matches;
        this.payments = payments;
        this.circuitBreakers = circuitBreakers;
    }

    /** UC « Réserver une place »: RG06 sales open, price from the backend (RG11), lock for 5 minutes. */
    public Reservation reserve(CurrentUser user, Long matchId, Long seatId) {
        SeatClient.SeatInfo seat;
        try {
            seat = seats.get(seatId);
        } catch (FeignException.NotFound e) {
            throw new NotFoundException("Place introuvable : " + seatId);
        }
        if (!seat.matchId().equals(matchId)) {
            throw new IllegalArgumentException("La place n'appartient pas à ce match");
        }
        MatchClient.Pricing pricing;
        try {
            pricing = matches.pricing(matchId, seat.sectionCode());
        } catch (FeignException.NotFound e) {
            throw new NotFoundException("Match ou tarif introuvable");
        }
        if (!pricing.salesOpen()) {
            throw new ConflictException("Les ventes ne sont pas ouvertes pour ce match");
        }

        Reservation reservation = reservations.save(
                new Reservation(user.id(), user.email(), matchId, seatId, pricing.price()));
        try {
            SeatClient.SeatInfo locked = seats.lock(seatId, new SeatClient.LockRequest(matchId, reservation.getId()));
            reservation.markLocked(locked.lockExpiresAt());
            return reservations.save(reservation);
        } catch (FeignException.Conflict e) {
            reservation.fail();
            reservations.save(reservation);
            throw new ConflictException("Cette place vient d'être prise");
        }
    }

    /**
     * UC « Payer ». The payment goes through a Resilience4J circuit breaker with a time limit.
     * A timeout or an unavailable Payment Service leaves the reservation PAYMENT_PENDING: no success is invented.
     */
    public PayOutcome pay(CurrentUser user, UUID reservationId) {
        Reservation reservation = getFor(user, reservationId);
        if (reservation.getStatus() == ReservationStatus.LOCKED && !reservation.isLockValid(Instant.now())) {
            throw new ConflictException("Le blocage de la place a expiré");
        }
        reservation.markPaymentPending();
        reservations.save(reservation);

        PaymentClient.PaymentRequest request = new PaymentClient.PaymentRequest(reservation.getId(),
                reservation.getAmount(), "reservation-" + reservation.getId());
        PaymentClient.PaymentResult result = circuitBreakers.create("payment").run(
                () -> payments.pay(request),
                error -> {
                    log.warn("Paiement de {} sans réponse ({}), à vérifier", reservationId, error.toString());
                    return null;
                });

        // Reload: the Kafka listener may already have confirmed the reservation while we waited.
        Reservation current = reservations.findById(reservationId).orElseThrow();
        if (result == null || "TO_VERIFY".equals(result.status()) || "PENDING".equals(result.status())) {
            return new PayOutcome(current, "TO_VERIFY", "Paiement en cours de vérification");
        }
        if ("REFUSED".equals(result.status())) {
            seats.release(current.getSeatId(), new SeatClient.ReservationRef(current.getId()));
            if (!current.isFinal()) {
                current.setPaymentId(result.paymentId());
                current.fail();
                current = reservations.save(current);
            }
            return new PayOutcome(current, result.status(), "Paiement refusé, place libérée");
        }
        return new PayOutcome(current, result.status(), "Paiement accepté, confirmation en cours");
    }

    public record PayOutcome(Reservation reservation, String paymentStatus, String message) {
    }

    /** Kafka PaymentSucceeded: the seat is sold if the lock is still ours, otherwise the client is refunded (RG09). */
    @Transactional
    public void onPaymentSucceeded(UUID reservationId, UUID paymentId) {
        reservations.findById(reservationId).ifPresent(r -> {
            if (r.isFinal()) {
                return;
            }
            r.setPaymentId(paymentId);
            try {
                seats.confirm(r.getSeatId(), new SeatClient.ReservationRef(r.getId()));
                r.confirm();
                events.bookingConfirmed(r);
            } catch (FeignException.Conflict e) {
                r.expire();
                events.refundRequested(r, "Paiement reçu après l'expiration du blocage");
            }
        });
    }

    /** Kafka PaymentRefused, for example after a timeout: free the seat. */
    @Transactional
    public void onPaymentRefused(UUID reservationId) {
        reservations.findById(reservationId).ifPresent(r -> {
            if (r.isFinal()) {
                return;
            }
            seats.release(r.getSeatId(), new SeatClient.ReservationRef(r.getId()));
            r.fail();
        });
    }

    /** Kafka SeatReleased: the lock expired before any payment. */
    @Transactional
    public void onSeatReleased(UUID reservationId) {
        reservations.findById(reservationId).ifPresent(r -> {
            if (r.getStatus() == ReservationStatus.LOCKED || r.getStatus() == ReservationStatus.PENDING) {
                r.expire();
            }
        });
    }

    /** Scheduler: reservations still LOCKED after their lock expired become EXPIRED. */
    @Transactional
    public int expireOverdue() {
        List<Reservation> overdue = reservations.findByStatusAndExpiresAtBefore(ReservationStatus.LOCKED, Instant.now());
        overdue.forEach(Reservation::expire);
        return overdue.size();
    }

    @Transactional(readOnly = true)
    public Reservation getFor(CurrentUser user, UUID id) {
        Reservation r = reservations.findById(id)
                .orElseThrow(() -> new NotFoundException("Réservation introuvable : " + id));
        if (!user.admin() && !r.getClientId().equals(user.id())) {
            throw new AccessDeniedException("Cette réservation appartient à un autre client");
        }
        return r;
    }

    @Transactional(readOnly = true)
    public List<Reservation> mine(CurrentUser user) {
        return reservations.findByClientIdOrderByCreatedAtDesc(user.id());
    }

    @Transactional(readOnly = true)
    public List<Reservation> search(Long matchId, ReservationStatus status) {
        if (matchId == null) {
            return status == null ? reservations.findAll() : reservations.findByStatusOrderByCreatedAtDesc(status);
        }
        return status == null ? reservations.findByMatchIdOrderByCreatedAtDesc(matchId)
                : reservations.findByMatchIdAndStatusOrderByCreatedAtDesc(matchId, status);
    }

    /** Figures for the sales dashboard and reports of Match Service. */
    @Transactional(readOnly = true)
    public SalesStats stats(Long matchId, LocalDateTime from, LocalDateTime to) {
        ZoneId zone = ZoneId.systemDefault();
        List<Reservation> inPeriod = reservations.findByMatchIdOrderByCreatedAtDesc(matchId).stream()
                .filter(r -> from == null || !r.getCreatedAt().isBefore(from.atZone(zone).toInstant()))
                .filter(r -> to == null || r.getCreatedAt().isBefore(to.atZone(zone).toInstant()))
                .toList();
        List<Reservation> confirmed = inPeriod.stream().filter(r -> r.getStatus() == ReservationStatus.CONFIRMED).toList();
        return new SalesStats(confirmed.size(),
                confirmed.stream().map(Reservation::getAmount).reduce(BigDecimal.ZERO, BigDecimal::add),
                (int) inPeriod.stream().filter(r -> r.getStatus() == ReservationStatus.PAYMENT_PENDING).count(),
                (int) inPeriod.stream().filter(r -> r.getStatus() == ReservationStatus.FAILED).count());
    }

    public record SalesStats(int soldCount, BigDecimal confirmedRevenue, int pendingPayments, int cancelledPayments) {
    }
}
