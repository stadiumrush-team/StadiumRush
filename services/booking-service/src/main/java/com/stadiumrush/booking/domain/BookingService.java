package com.stadiumrush.booking.domain;

import com.stadiumrush.booking.client.MatchServiceClient;
import com.stadiumrush.booking.client.MatchServiceClient.MatchSummaryResponse;
import com.stadiumrush.booking.client.MatchServiceClient.SectionPriceResponse;
import com.stadiumrush.booking.client.PaymentClient;
import com.stadiumrush.booking.client.PaymentClient.PaymentChargeRequest;
import com.stadiumrush.booking.client.PaymentClient.PaymentOutcome;
import com.stadiumrush.booking.client.PaymentClient.PaymentResult;
import com.stadiumrush.booking.client.SeatServiceClient;
import com.stadiumrush.booking.client.SeatServiceClient.LockSeatRequest;
import com.stadiumrush.booking.client.SeatServiceClient.ReservationRequest;
import com.stadiumrush.booking.client.SeatServiceClient.SeatDetailResponse;
import com.stadiumrush.booking.domain.BookingExceptions.BookingAccessDeniedException;
import com.stadiumrush.booking.domain.BookingExceptions.BookingConflictException;
import com.stadiumrush.booking.domain.BookingExceptions.BookingNotFoundException;
import com.stadiumrush.booking.domain.BookingExceptions.ExternalServiceUnavailableException;
import com.stadiumrush.booking.domain.BookingRepository.StatusTotal;
import com.stadiumrush.booking.messaging.BookingEventPublisher;
import feign.FeignException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Example;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionOperations;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.UUID;

@Service
public class BookingService {

    private static final Logger log = LoggerFactory.getLogger(BookingService.class);

    private final BookingRepository bookingRepository;
    private final SeatServiceClient seatServiceClient;
    private final MatchServiceClient matchServiceClient;
    private final PaymentClient paymentClient;
    private final ObjectProvider<BookingEventPublisher> publisher;
    private final TransactionOperations transaction;

    public BookingService(BookingRepository bookingRepository,
                          SeatServiceClient seatServiceClient,
                          MatchServiceClient matchServiceClient,
                          PaymentClient paymentClient,
                          ObjectProvider<BookingEventPublisher> publisher,
                          TransactionOperations transaction) {
        this.bookingRepository = bookingRepository;
        this.seatServiceClient = seatServiceClient;
        this.matchServiceClient = matchServiceClient;
        this.paymentClient = paymentClient;
        this.publisher = publisher;
        this.transaction = transaction;
    }

    // F04 : créer une réservation et bloquer la place 5 minutes via seat-service
    public Booking createBooking(Long matchId, Long seatId, String customerId, String idempotencyKey) {
        String normalizedKey = normalizeKey(idempotencyKey);
        if (normalizedKey != null) {
            Optional<Booking> existing = bookingRepository.findByIdempotencyKey(normalizedKey);
            if (existing.isPresent()) {
                Booking booking = existing.get();
                if (!booking.getCustomerId().equals(customerId)) {
                    throw new BookingConflictException("Clé d'idempotence déjà utilisée");
                }
                return booking;
            }
        }

        // 1. Vérifier que le match existe et que les ventes sont ouvertes
        MatchSummaryResponse match = fetchMatch(matchId);
        verifySalesOpen(match);

        // 2. Récupérer la place pour connaître sa section et vérifier son match
        SeatDetailResponse seat = fetchSeat(seatId);
        if (!matchId.equals(seat.matchId())) {
            throw new BookingNotFoundException("La place " + seatId + " n'appartient pas au match " + matchId);
        }

        // 3. Récupérer le tarif serveur depuis match-service (jamais depuis le navigateur)
        SectionPriceResponse sectionPrice = fetchSectionPrice(matchId, seat.sectionCode());

        // 4. Générer reservationId et bloquer la place dans seat-service (@Version empêche la double réservation)
        UUID reservationId = UUID.randomUUID();
        SeatDetailResponse lockedSeat = lockSeatInSeatService(seatId, matchId, reservationId);

        // 5. Enregistrer la réservation ; libérer la place si l'enregistrement échoue (compensation)
        Booking booking = new Booking();
        booking.setId(reservationId);
        booking.setMatchId(matchId);
        booking.setSeatId(seatId);
        booking.setSeatLabel(lockedSeat.label());
        booking.setSectionCode(lockedSeat.sectionCode());
        booking.setCustomerId(customerId);
        booking.setAmount(sectionPrice.price());
        booking.setCurrency(sectionPrice.currency());
        booking.setStatus(BookingStatus.PENDING_PAYMENT);
        booking.setLockExpiresAt(lockedSeat.lockExpiresAt());
        booking.setIdempotencyKey(normalizedKey);

        try {
            return bookingRepository.saveAndFlush(booking);
        } catch (DataIntegrityViolationException e) {
            releaseSeatQuietly(seatId, reservationId);
            if (normalizedKey != null) {
                Optional<Booking> winner = bookingRepository.findByIdempotencyKey(normalizedKey);
                if (winner.isPresent() && winner.get().getCustomerId().equals(customerId)) {
                    return winner.get();
                }
            }
            throw new BookingConflictException("Une réservation identique est déjà en cours");
        } catch (RuntimeException e) {
            releaseSeatQuietly(seatId, reservationId);
            throw e;
        }
    }

    @Transactional(readOnly = true)
    public List<Booking> listCustomerBookings(String customerId) {
        return bookingRepository.findByCustomerIdOrderByCreatedAtDesc(customerId);
    }

    @Transactional(readOnly = true)
    public Booking getBooking(UUID bookingId, String customerId, boolean isAdmin) {
        Booking booking = findById(bookingId);
        ensureAccess(booking, customerId, isAdmin);
        return booking;
    }

    @Transactional(readOnly = true)
    public Booking getInternalBooking(UUID bookingId) {
        return findById(bookingId);
    }

    // Toutes les réservations d'un match, pour le rapport de ventes de match-service
    @Transactional(readOnly = true)
    public List<Booking> getInternalBookingsByMatch(Long matchId) {
        return bookingRepository.findByMatchId(matchId);
    }

    // Vue ADMIN : les réservations les plus récentes d'abord, filtrées par match et par état si demandé
    @Transactional(readOnly = true)
    public Page<Booking> searchBookings(Long matchId, BookingStatus status, int page, int size) {
        Booking filter = new Booking();
        filter.setMatchId(matchId);
        filter.setStatus(status);
        return bookingRepository.findAll(Example.of(filter),
                PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt")));
    }

    // Vue ADMIN : les ventes par match. Seules les réservations confirmées comptent dans la recette (F09).
    @Transactional(readOnly = true)
    public List<MatchSales> summarizeSales() {
        Map<Long, Map<BookingStatus, Long>> counts = new TreeMap<>();
        Map<Long, BigDecimal> revenue = new HashMap<>();
        for (StatusTotal total : bookingRepository.totalsByMatchAndStatus()) {
            counts.computeIfAbsent(total.getMatchId(), id -> new EnumMap<>(BookingStatus.class))
                    .put(total.getStatus(), total.getCount());
            if (total.getStatus() == BookingStatus.CONFIRMED) {
                revenue.put(total.getMatchId(), total.getAmount());
            }
        }
        return counts.entrySet().stream()
                .map(e -> new MatchSales(e.getKey(), revenue.getOrDefault(e.getKey(), BigDecimal.ZERO), e.getValue()))
                .toList();
    }

    public record MatchSales(Long matchId, BigDecimal revenue, Map<BookingStatus, Long> counts) {
    }

    // F05 + F06 : initier le paiement (hors transaction DB pour ne pas bloquer le pool si paiement lent)
    public Booking payBooking(UUID bookingId, String customerId, boolean isAdmin, String scenario) {
        Booking booking = findById(bookingId);
        ensureAccess(booking, customerId, isAdmin);

        if (booking.getStatus() == BookingStatus.CONFIRMED) {
            return booking; // idempotent : jamais deux débits pour la même réservation
        }
        if (booking.getStatus() == BookingStatus.REFUND_REQUIRED) {
            throw new BookingConflictException(
                    "Le paiement avait réussi après expiration du blocage ; un remboursement est en cours.");
        }
        if (booking.getStatus() != BookingStatus.PENDING_PAYMENT) {
            throw new BookingConflictException(
                    "Cette réservation ne peut plus être payée (statut : " + booking.getStatus() + ").");
        }
        if (booking.isLockExpired(LocalDateTime.now())) {
            transaction.execute(tx -> markExpired(bookingId));
            throw new BookingConflictException(
                    "Le blocage de 5 minutes a expiré. La place a été libérée, veuillez recommencer.");
        }

        PaymentResult result = paymentClient.charge(new PaymentChargeRequest(
                booking.getId(),
                booking.getMatchId(),
                booking.getSeatId(),
                booking.getCustomerId(),
                booking.getAmount(),
                booking.getCurrency(),
                scenario));

        // Appels internes à la classe : @Transactional ne s'applique pas, la transaction est donc ouverte ici
        return switch (result.outcome()) {
            case SUCCEEDED -> transaction.execute(tx ->
                    confirmAfterPayment(bookingId, result.reference()));
            case REFUSED -> transaction.execute(tx ->
                    handlePaymentFailure(bookingId, result.reference(), result.message()));
            case UNAVAILABLE -> throw new ExternalServiceUnavailableException(
                    result.message() != null ? result.message() : "Service de paiement temporairement indisponible");
        };
    }

    // Confirmer une réservation après un paiement réussi (utilisé par REST et par Kafka)
    @Transactional
    public Booking confirmAfterPayment(UUID bookingId, String paymentReference) {
        Booking booking = findByIdForUpdate(bookingId);
        if (booking.getStatus() == BookingStatus.CONFIRMED) {
            return booking; // idempotent
        }
        if (booking.getStatus() == BookingStatus.REFUND_REQUIRED) {
            return booking; // idempotent : remboursement déjà enregistré
        }
        if (booking.getStatus() != BookingStatus.PENDING_PAYMENT) {
            // F06 : paiement reçu après expiration / annulation / refus -> remboursement requis, pas de vente
            return markRefundRequired(booking, paymentReference,
                    "Paiement réussi alors que la réservation n'était plus valide (" + booking.getStatus() + ")");
        }
        if (booking.isLockExpired(LocalDateTime.now())) {
            releaseSeatQuietly(booking.getSeatId(), booking.getId());
            return markRefundRequired(booking, paymentReference,
                    "Paiement réussi après l'expiration du blocage de la place");
        }

        try {
            seatServiceClient.confirmSeat(booking.getSeatId(), new ReservationRequest(booking.getId()));
        } catch (FeignException.Conflict e) {
            // F06 : la place a expiré côté seat-service juste avant la confirmation
            return markRefundRequired(booking, paymentReference,
                    "Le blocage de la place avait expiré au moment de la confirmation");
        } catch (FeignException e) {
            throw new ExternalServiceUnavailableException(
                    "Impossible de confirmer la place auprès du service des places", e);
        }

        booking.setStatus(BookingStatus.CONFIRMED);
        booking.setPaymentReference(paymentReference);
        booking.setFailureReason(null);
        Booking saved = bookingRepository.saveAndFlush(booking);
        publisher.ifAvailable(p -> p.bookingConfirmed(saved));
        return saved;
    }

    // Résultat reçu par Kafka : le montant débité doit être celui de la réservation (RG11)
    @Transactional
    public Booking confirmAfterPaymentEvent(UUID bookingId, String paymentReference, BigDecimal amount,
                                            String currency) {
        Booking booking = findByIdForUpdate(bookingId);
        if (amount == null || booking.getAmount().compareTo(amount) != 0
                || !booking.getCurrency().equalsIgnoreCase(currency)) {
            throw new BookingConflictException("Montant payé (" + amount + " " + currency
                    + ") différent de celui de la réservation (" + booking.getAmount() + " "
                    + booking.getCurrency() + ")");
        }
        return confirmAfterPayment(bookingId, paymentReference);
    }

    // Traiter un refus de paiement : libérer immédiatement la place (F06)
    @Transactional
    public Booking handlePaymentFailure(UUID bookingId, String paymentReference, String reason) {
        Booking booking = findByIdForUpdate(bookingId);
        if (booking.getStatus() == BookingStatus.CONFIRMED
                || booking.getStatus() == BookingStatus.REFUND_REQUIRED
                || booking.getStatus() == BookingStatus.PAYMENT_FAILED) {
            return booking; // ne jamais écraser un paiement réussi ou un état déjà traité
        }
        if (booking.getStatus() == BookingStatus.EXPIRED || booking.getStatus() == BookingStatus.CANCELLED) {
            return booking;
        }

        String finalReason = reason != null && !reason.isBlank() ? reason : "Paiement refusé";
        booking.setStatus(BookingStatus.PAYMENT_FAILED);
        booking.setPaymentReference(paymentReference);
        booking.setFailureReason(finalReason);
        Booking saved = bookingRepository.saveAndFlush(booking);

        releaseSeatQuietly(saved.getSeatId(), saved.getId());
        publisher.ifAvailable(p -> p.bookingCancelled(saved, finalReason));
        return saved;
    }

    // Annuler une réservation en attente et libérer immédiatement la place
    @Transactional
    public Booking cancelBooking(UUID bookingId, String customerId, boolean isAdmin) {
        Booking booking = findByIdForUpdate(bookingId);
        ensureAccess(booking, customerId, isAdmin);

        if (booking.getStatus() == BookingStatus.CANCELLED) {
            return booking; // idempotent
        }
        if (booking.getStatus() != BookingStatus.PENDING_PAYMENT) {
            throw new BookingConflictException(
                    "Impossible d'annuler une réservation au statut " + booking.getStatus());
        }

        booking.setStatus(BookingStatus.CANCELLED);
        booking.setFailureReason(booking.getCustomerId().equals(customerId)
                ? "Annulée par le client"
                : "Annulée par l'administrateur");
        Booking saved = bookingRepository.saveAndFlush(booking);

        releaseSeatQuietly(saved.getSeatId(), saved.getId());
        publisher.ifAvailable(p -> p.bookingCancelled(saved, saved.getFailureReason()));
        return saved;
    }

    // Appelé par le listener Kafka seat-released
    @Transactional
    public boolean markExpiredFromSeatEvent(UUID reservationId) {
        Optional<Booking> opt = bookingRepository.findByIdForUpdate(reservationId);
        if (opt.isEmpty()) {
            return false;
        }
        Booking booking = opt.get();
        if (booking.getStatus() != BookingStatus.PENDING_PAYMENT) {
            return false;
        }
        booking.setStatus(BookingStatus.EXPIRED);
        booking.setFailureReason("Blocage expiré");
        Booking saved = bookingRepository.saveAndFlush(booking);
        publisher.ifAvailable(p -> p.bookingCancelled(saved, saved.getFailureReason()));
        return true;
    }

    // Filet de sécurité exécuté par ExpiredBookingScheduler
    @Transactional
    public int expirePendingBookings() {
        List<Booking> expired = bookingRepository.findByStatusAndLockExpiresAtLessThanEqual(
                BookingStatus.PENDING_PAYMENT, LocalDateTime.now());
        for (Booking booking : expired) {
            booking.setStatus(BookingStatus.EXPIRED);
            booking.setFailureReason("Blocage expiré");
            releaseSeatQuietly(booking.getSeatId(), booking.getId());
            publisher.ifAvailable(p -> p.bookingCancelled(booking, booking.getFailureReason()));
        }
        if (!expired.isEmpty()) {
            bookingRepository.saveAll(expired);
        }
        return expired.size();
    }

    private Booking markExpired(UUID bookingId) {
        Booking booking = findByIdForUpdate(bookingId);
        if (booking.getStatus() == BookingStatus.PENDING_PAYMENT) {
            booking.setStatus(BookingStatus.EXPIRED);
            booking.setFailureReason("Blocage expiré");
            Booking saved = bookingRepository.saveAndFlush(booking);
            releaseSeatQuietly(saved.getSeatId(), saved.getId());
            publisher.ifAvailable(p -> p.bookingCancelled(saved, saved.getFailureReason()));
            return saved;
        }
        return booking;
    }

    private Booking markRefundRequired(Booking booking, String paymentReference, String reason) {
        booking.setStatus(BookingStatus.REFUND_REQUIRED);
        booking.setPaymentReference(paymentReference);
        booking.setFailureReason(reason);
        Booking saved = bookingRepository.saveAndFlush(booking);
        publisher.ifAvailable(p -> p.refundRequested(saved, reason));
        log.warn("Remboursement requis pour la réservation {} (paiement {}) : {}",
                saved.getId(), paymentReference, reason);
        return saved;
    }

    private Booking findById(UUID bookingId) {
        return bookingRepository.findById(bookingId)
                .orElseThrow(() -> new BookingNotFoundException("Réservation introuvable : " + bookingId));
    }

    // À utiliser avant tout changement d'état : une demande simultanée attend, puis lit l'état à jour
    private Booking findByIdForUpdate(UUID bookingId) {
        return bookingRepository.findByIdForUpdate(bookingId)
                .orElseThrow(() -> new BookingNotFoundException("Réservation introuvable : " + bookingId));
    }

    private void ensureAccess(Booking booking, String customerId, boolean isAdmin) {
        if (!isAdmin && !booking.getCustomerId().equals(customerId)) {
            throw new BookingAccessDeniedException("Accès refusé à cette réservation");
        }
    }

    private MatchSummaryResponse fetchMatch(Long matchId) {
        try {
            return matchServiceClient.getMatch(matchId);
        } catch (FeignException.NotFound e) {
            throw new BookingNotFoundException("Match introuvable : " + matchId);
        } catch (FeignException e) {
            throw new ExternalServiceUnavailableException(
                    "Le service des matchs est temporairement indisponible", e);
        }
    }

    private void verifySalesOpen(MatchSummaryResponse match) {
        if (!"SALES_OPEN".equalsIgnoreCase(match.status())) {
            throw new BookingConflictException("Les ventes ne sont pas ouvertes pour ce match");
        }
        LocalDateTime now = LocalDateTime.now();
        if (match.salesOpenAt() != null && now.isBefore(match.salesOpenAt())) {
            throw new BookingConflictException("Les ventes n'ont pas encore ouvert pour ce match");
        }
        if (match.salesCloseAt() != null && !now.isBefore(match.salesCloseAt())) {
            throw new BookingConflictException("Les ventes sont fermées pour ce match");
        }
    }

    private SeatDetailResponse fetchSeat(Long seatId) {
        try {
            return seatServiceClient.getSeat(seatId);
        } catch (FeignException.NotFound e) {
            throw new BookingNotFoundException("Place introuvable : " + seatId);
        } catch (FeignException e) {
            throw new ExternalServiceUnavailableException(
                    "Le service des places est temporairement indisponible", e);
        }
    }

    private SectionPriceResponse fetchSectionPrice(Long matchId, String sectionCode) {
        try {
            List<SectionPriceResponse> prices = matchServiceClient.getPrices(matchId);
            return prices.stream()
                    .filter(p -> p.sectionCode() != null && p.sectionCode().equalsIgnoreCase(sectionCode))
                    .findFirst()
                    .orElseThrow(() -> new BookingConflictException(
                            "Aucun tarif configuré pour la section " + sectionCode));
        } catch (FeignException.NotFound e) {
            throw new BookingNotFoundException("Tarifs introuvables pour le match " + matchId);
        } catch (FeignException e) {
            throw new ExternalServiceUnavailableException(
                    "Impossible de récupérer les tarifs auprès du service des matchs", e);
        }
    }

    private SeatDetailResponse lockSeatInSeatService(Long seatId, Long matchId, UUID reservationId) {
        try {
            return seatServiceClient.lockSeat(seatId, new LockSeatRequest(matchId, reservationId));
        } catch (FeignException.Conflict e) {
            throw new BookingConflictException("Cette place vient d'être prise ou est déjà vendue");
        } catch (FeignException.NotFound e) {
            throw new BookingNotFoundException("Place introuvable : " + seatId);
        } catch (FeignException e) {
            throw new ExternalServiceUnavailableException(
                    "Le service des places est temporairement indisponible", e);
        }
    }

    private void releaseSeatQuietly(Long seatId, UUID reservationId) {
        try {
            seatServiceClient.releaseSeat(seatId, new ReservationRequest(reservationId));
        } catch (RuntimeException e) {
            log.warn("Échec de la libération de la place {} pour la réservation {} : {}",
                    seatId, reservationId, e.getMessage());
        }
    }

    private static String normalizeKey(String key) {
        if (key == null) {
            return null;
        }
        String trimmed = key.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
