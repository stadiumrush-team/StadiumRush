package com.stadiumrush.payment.domain;

import com.stadiumrush.payment.domain.PaymentExceptions.PaymentConflictException;
import com.stadiumrush.payment.domain.PaymentExceptions.PaymentNotFoundException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

// Écritures en base, en transactions courtes : aucune n'est ouverte pendant l'appel à la banque simulée
@Component
public class PaymentLedger {

    private static final Logger log = LoggerFactory.getLogger(PaymentLedger.class);

    private final PaymentRepository payments;
    private final RefundRepository refunds;

    public PaymentLedger(PaymentRepository payments, RefundRepository refunds) {
        this.payments = payments;
        this.refunds = refunds;
    }

    // Ouvre une tentative, ou renvoie le paiement existant s'il est en cours ou terminé.
    // Deux demandes simultanées : la contrainte unique ou @Version fait échouer la seconde.
    @Transactional
    public StartedPayment start(ChargeCommand command, SimulationScenario scenario) {
        Optional<Payment> existing = payments.findByReservationId(command.reservationId());
        if (existing.isPresent()) {
            Payment payment = existing.get();
            ensureSameCharge(payment, command);
            if (payment.getStatus() != PaymentStatus.UNAVAILABLE) {
                return new StartedPayment(payment, null);
            }
            PaymentAttempt retry = payment.startAttempt(scenario);
            return new StartedPayment(payments.saveAndFlush(payment), retry.getId());
        }

        Payment payment = new Payment(
                command.reservationId(),
                command.idempotencyKey(),
                command.customerId(),
                command.matchId(),
                command.seatId(),
                command.amount(),
                command.currency());
        PaymentAttempt first = payment.startAttempt(scenario);
        return new StartedPayment(payments.saveAndFlush(payment), first.getId());
    }

    @Transactional
    public Payment complete(UUID paymentId, UUID attemptId, PaymentStatus result, String message) {
        Payment payment = payments.findById(paymentId)
                .orElseThrow(() -> new PaymentNotFoundException("Paiement introuvable : " + paymentId));
        if (!payment.completeAttempt(attemptId, result, message)) {
            log.warn("Réponse tardive ignorée pour le paiement {} (statut {})",
                    payment.getReference(), payment.getStatus());
        }
        return payments.saveAndFlush(payment);
    }

    // Le service s'est arrêté pendant un paiement : rien n'a été débité, le client peut réessayer
    @Transactional
    public int releaseStale(Instant limit) {
        List<Payment> stale = payments.findByStatusInAndUpdatedAtBefore(
                EnumSet.of(PaymentStatus.PENDING, PaymentStatus.TO_VERIFY), limit);
        stale.forEach(p -> p.abandonAttempt("Paiement interrompu, aucun débit effectué"));
        return stale.size();
    }

    // RG09 : rembourse une seule fois, même si l'événement est reçu plusieurs fois
    @Transactional
    public boolean refund(UUID reservationId, String reason) {
        Payment payment = payments.findByReservationId(reservationId)
                .orElseThrow(() -> new PaymentNotFoundException(
                        "Aucun paiement pour la réservation " + reservationId));
        if (payment.getStatus() == PaymentStatus.REFUNDED) {
            return false;
        }
        payment.markRefunded();
        refunds.save(new Refund(payment, reason));
        return true;
    }

    private void ensureSameCharge(Payment payment, ChargeCommand command) {
        if (payment.getAmount().compareTo(command.amount()) != 0
                || !payment.getCurrency().equalsIgnoreCase(command.currency())) {
            throw new PaymentConflictException(
                    "Cette réservation a déjà un paiement avec un autre montant");
        }
    }

    public record ChargeCommand(
            UUID reservationId,
            String idempotencyKey,
            Long matchId,
            Long seatId,
            String customerId,
            BigDecimal amount,
            String currency) {
    }

    // attemptId est vide quand aucune nouvelle tentative n'a été ouverte
    public record StartedPayment(Payment payment, UUID attemptId) {
    }
}
