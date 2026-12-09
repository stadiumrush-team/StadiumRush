package com.stadiumrush.payment.domain;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.stadiumrush.common.events.PaymentRefused;
import com.stadiumrush.common.events.PaymentSucceeded;
import com.stadiumrush.common.events.Topics;
import com.stadiumrush.common.web.NotFoundException;

@Service
public class PaymentService {

    private static final Logger log = LoggerFactory.getLogger(PaymentService.class);

    private final PaymentRepository payments;
    private final PaymentSimulator simulator;
    private final KafkaTemplate<String, Object> kafka;

    PaymentService(PaymentRepository payments, PaymentSimulator simulator, KafkaTemplate<String, Object> kafka) {
        this.payments = payments;
        this.simulator = simulator;
        this.kafka = kafka;
    }

    /**
     * Pays a reservation. The amount comes from Booking Service, never from the client (RG11).
     * Calling again with the same idempotency key returns the first payment (RG12).
     * No transaction is held while the simulated bank answers.
     */
    public Payment pay(UUID reservationId, BigDecimal amount, String idempotencyKey) {
        var existing = payments.findByIdempotencyKey(idempotencyKey);
        if (existing.isPresent()) {
            return existing.get();
        }
        Payment payment;
        try {
            payment = payments.save(new Payment(reservationId, idempotencyKey, amount, simulator.scenario()));
        } catch (DataIntegrityViolationException e) {
            return payments.findByIdempotencyKey(idempotencyKey).orElseThrow();
        }

        long start = System.currentTimeMillis();
        PaymentStatus result = simulator.process(payment.getScenario());
        payment.recordAttempt(result, System.currentTimeMillis() - start);
        payment = payments.save(payment);

        if (result == PaymentStatus.SUCCEEDED) {
            kafka.send(Topics.PAYMENT_SUCCEEDED, reservationId.toString(),
                    new PaymentSucceeded(UUID.randomUUID(), payment.getId(), reservationId, amount));
        } else if (result == PaymentStatus.REFUSED) {
            kafka.send(Topics.PAYMENT_REFUSED, reservationId.toString(),
                    new PaymentRefused(UUID.randomUUID(), payment.getId(), reservationId, "Refus simulé"));
        }
        log.info("Paiement {} pour la réservation {} : {}", payment.getReference(), reservationId, result);
        return payment;
    }

    @Transactional
    public void refund(UUID paymentId, UUID reservationId, String reason) {
        Payment payment = (paymentId != null ? payments.findById(paymentId)
                : payments.findByIdempotencyKey("reservation-" + reservationId))
                .orElseThrow(() -> new NotFoundException("Paiement introuvable pour la réservation " + reservationId));
        if (payment.getStatus() == PaymentStatus.REFUNDED) {
            return;
        }
        payment.refund(reason);
        log.info("Remboursement simulé du paiement {} : {}", payment.getReference(), reason);
    }

    @Transactional(readOnly = true)
    public List<Payment> list(PaymentStatus status) {
        return status == null ? payments.findAllByOrderByCreatedAtDesc() : payments.findByStatusOrderByCreatedAtDesc(status);
    }

    @Transactional(readOnly = true)
    public Payment get(UUID id) {
        return payments.findById(id).orElseThrow(() -> new NotFoundException("Paiement introuvable : " + id));
    }

    @Transactional(readOnly = true)
    public List<Refund> refunds() {
        return payments.findByRefundIsNotNullOrderByCreatedAtDesc().stream().map(Payment::getRefund).toList();
    }
}
