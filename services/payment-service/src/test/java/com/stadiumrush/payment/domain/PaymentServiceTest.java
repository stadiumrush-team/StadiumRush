package com.stadiumrush.payment.domain;

import com.stadiumrush.payment.domain.PaymentExceptions.PaymentAccessDeniedException;
import com.stadiumrush.payment.domain.PaymentExceptions.PaymentConflictException;
import com.stadiumrush.payment.domain.PaymentLedger.ChargeCommand;
import com.stadiumrush.payment.domain.PaymentLedger.StartedPayment;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
class PaymentServiceTest {

    @Autowired
    private PaymentService service;

    @Autowired
    private PaymentLedger ledger;

    @Autowired
    private RefundRepository refunds;

    @Test
    void repeatedChargeKeepsTheFirstPayment() {
        ChargeCommand command = command(UUID.randomUUID(), "35.00");

        Payment first = service.charge(command, SimulationScenario.SUCCESS);
        Payment second = service.charge(command, SimulationScenario.REFUSED);

        assertThat(second.getId()).isEqualTo(first.getId());
        assertThat(second.getStatus()).isEqualTo(PaymentStatus.SUCCEEDED);
        assertThat(second.getAttempts()).hasSize(1);
    }

    @Test
    void simultaneousChargesDebitOnlyOnce() throws Exception {
        ChargeCommand command = command(UUID.randomUUID(), "35.00");
        int clients = 20;
        CountDownLatch start = new CountDownLatch(1);
        List<Future<Payment>> results = new ArrayList<>();

        try (var executor = Executors.newFixedThreadPool(clients)) {
            for (int i = 0; i < clients; i++) {
                results.add(executor.submit(() -> {
                    start.await();
                    return service.charge(command, SimulationScenario.SUCCESS);
                }));
            }
            start.countDown();
            for (Future<Payment> result : results) {
                assertThat(result.get().getStatus()).isIn(PaymentStatus.PENDING, PaymentStatus.SUCCEEDED);
            }
        }

        Payment payment = service.getByReservation(command.reservationId(), "client-1", false);
        assertThat(payment.getStatus()).isEqualTo(PaymentStatus.SUCCEEDED);
        assertThat(payment.getAttempts()).hasSize(1);
    }

    @Test
    void bankFailureCanBeRetriedButRefusalIsFinal() {
        ChargeCommand command = command(UUID.randomUUID(), "35.00");

        assertThat(service.charge(command, SimulationScenario.FAILURE).getStatus())
                .isEqualTo(PaymentStatus.UNAVAILABLE);
        assertThat(service.charge(command, SimulationScenario.REFUSED).getStatus())
                .isEqualTo(PaymentStatus.REFUSED);

        Payment last = service.charge(command, SimulationScenario.SUCCESS);
        assertThat(last.getStatus()).isEqualTo(PaymentStatus.REFUSED);
        assertThat(last.getAttempts()).extracting(PaymentAttempt::getResult)
                .containsExactly(PaymentStatus.UNAVAILABLE, PaymentStatus.REFUSED);
    }

    @Test
    void slowPaymentIsToVerifyThenSucceeds() throws Exception {
        ChargeCommand command = command(UUID.randomUUID(), "35.00");

        try (var executor = Executors.newSingleThreadExecutor()) {
            Future<Payment> slow = executor.submit(() -> service.charge(command, SimulationScenario.SLOW));
            Thread.sleep(300);

            assertThat(service.charge(command, SimulationScenario.SUCCESS).getStatus())
                    .isEqualTo(PaymentStatus.TO_VERIFY);
            assertThat(slow.get().getStatus()).isEqualTo(PaymentStatus.SUCCEEDED);
        }
    }

    @Test
    void otherAmountOrReusedKeyIsRejected() {
        ChargeCommand command = command(UUID.randomUUID(), "35.00");
        service.charge(command, SimulationScenario.SUCCESS);

        assertThatThrownBy(() -> service.charge(command(command.reservationId(), "1.00"), null))
                .isInstanceOf(PaymentConflictException.class);

        ChargeCommand reusedKey = new ChargeCommand(UUID.randomUUID(), command.idempotencyKey(), 1L, 2L,
                "client-1", new BigDecimal("35.00"), "EUR");
        assertThatThrownBy(() -> service.charge(reusedKey, null))
                .isInstanceOf(PaymentConflictException.class);
    }

    @Test
    void interruptedPaymentBecomesPayableAndIgnoresLateAnswer() {
        ChargeCommand command = command(UUID.randomUUID(), "35.00");
        StartedPayment started = ledger.start(command, SimulationScenario.SLOW);

        ledger.releaseStale(Instant.now().plusSeconds(1));
        Payment late = ledger.complete(
                started.payment().getId(), started.attemptId(), PaymentStatus.SUCCEEDED, "Trop tard");
        assertThat(late.getStatus()).isEqualTo(PaymentStatus.UNAVAILABLE);

        assertThat(service.charge(command, SimulationScenario.SUCCESS).getStatus())
                .isEqualTo(PaymentStatus.SUCCEEDED);
    }

    @Test
    void refundHappensOnlyOnceAndOnlyAfterSuccess() {
        ChargeCommand paid = command(UUID.randomUUID(), "35.00");
        service.charge(paid, SimulationScenario.SUCCESS);
        service.refund(paid.reservationId(), "Blocage expiré");
        service.refund(paid.reservationId(), "Blocage expiré");

        assertThat(refunds.findAllByOrderByRefundedAtDesc())
                .filteredOn(r -> r.getPayment().getReservationId().equals(paid.reservationId()))
                .singleElement()
                .satisfies(r -> assertThat(r.getAmount()).isEqualByComparingTo("35.00"));
        assertThat(service.charge(paid, SimulationScenario.SUCCESS).getStatus()).isEqualTo(PaymentStatus.REFUNDED);

        ChargeCommand refused = command(UUID.randomUUID(), "35.00");
        service.charge(refused, SimulationScenario.REFUSED);
        assertThatThrownBy(() -> service.refund(refused.reservationId(), "Erreur"))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void customerCannotReadSomeoneElsesPayment() {
        Payment payment = service.charge(command(UUID.randomUUID(), "35.00"), SimulationScenario.SUCCESS);

        assertThatThrownBy(() -> service.get(payment.getId(), "client-2", false))
                .isInstanceOf(PaymentAccessDeniedException.class);
        assertThat(service.get(payment.getId(), "admin", true).getId()).isEqualTo(payment.getId());
    }

    private ChargeCommand command(UUID reservationId, String amount) {
        return new ChargeCommand(reservationId, reservationId.toString(), 1L, 10L,
                "client-1", new BigDecimal(amount), "EUR");
    }
}
