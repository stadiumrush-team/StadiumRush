package com.stadiumrush.payment.domain;

import com.stadiumrush.payment.domain.BankSimulator.BankAnswer;
import com.stadiumrush.payment.domain.PaymentExceptions.PaymentAccessDeniedException;
import com.stadiumrush.payment.domain.PaymentExceptions.PaymentConflictException;
import com.stadiumrush.payment.domain.PaymentExceptions.PaymentNotFoundException;
import com.stadiumrush.payment.domain.PaymentLedger.ChargeCommand;
import com.stadiumrush.payment.domain.PaymentLedger.StartedPayment;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.stereotype.Service;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

@Service
public class PaymentService {

    private static final Logger log = LoggerFactory.getLogger(PaymentService.class);

    private final PaymentLedger ledger;
    private final PaymentRepository payments;
    private final RefundRepository refunds;
    private final BankSimulator bank;

    public PaymentService(PaymentLedger ledger, PaymentRepository payments, RefundRepository refunds,
                          BankSimulator bank) {
        this.ledger = ledger;
        this.payments = payments;
        this.refunds = refunds;
        this.bank = bank;
    }

    // F05 : payer une réservation. Une demande répétée renvoie le résultat déjà connu, sans second débit.
    public Payment charge(ChargeCommand command, SimulationScenario requestedScenario) {
        SimulationScenario scenario = requestedScenario != null ? requestedScenario : bank.getDefaultScenario();

        StartedPayment started;
        try {
            started = ledger.start(command, scenario);
        } catch (DataIntegrityViolationException | ObjectOptimisticLockingFailureException e) {
            // Une demande simultanée a gagné : on renvoie son paiement, même s'il est encore en cours
            return payments.findByReservationId(command.reservationId())
                    .orElseThrow(() -> new PaymentConflictException("Clé d'idempotence déjà utilisée"));
        }
        if (started.attemptId() == null) {
            return started.payment();
        }

        BankAnswer answer = bank.debit(scenario);
        Payment payment = ledger.complete(
                started.payment().getId(), started.attemptId(), answer.result(), answer.message());
        log.info("Paiement {} pour la réservation {} : {}",
                payment.getReference(), payment.getReservationId(), payment.getStatus());
        return payment;
    }

    public void refund(UUID reservationId, String reason) {
        if (ledger.refund(reservationId, reason)) {
            log.info("Réservation {} remboursée : {}", reservationId, reason);
        }
    }

    public Payment get(UUID id, String requesterId, boolean isAdmin) {
        Payment payment = payments.findById(id)
                .orElseThrow(() -> new PaymentNotFoundException("Paiement introuvable : " + id));
        return ensureAccess(payment, requesterId, isAdmin);
    }

    public Payment getByReservation(UUID reservationId, String requesterId, boolean isAdmin) {
        Payment payment = payments.findByReservationId(reservationId)
                .orElseThrow(() -> new PaymentNotFoundException(
                        "Aucun paiement pour la réservation " + reservationId));
        return ensureAccess(payment, requesterId, isAdmin);
    }

    public List<Payment> listByCustomer(String customerId) {
        return payments.findByCustomerIdOrderByCreatedAtDesc(customerId);
    }

    public List<Payment> listByStatus(Collection<PaymentStatus> statuses) {
        return payments.findByStatusInOrderByCreatedAtDesc(statuses);
    }

    public List<Refund> listRefunds() {
        return refunds.findAllByOrderByRefundedAtDesc();
    }

    private Payment ensureAccess(Payment payment, String requesterId, boolean isAdmin) {
        if (!isAdmin && !payment.getCustomerId().equals(requesterId)) {
            throw new PaymentAccessDeniedException("Accès refusé à ce paiement");
        }
        return payment;
    }
}
