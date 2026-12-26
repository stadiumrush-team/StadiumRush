package com.stadiumrush.payment.domain;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;

// Débloque les paiements restés en cours après un arrêt du service
@Component
public class StalePaymentScheduler {

    private static final Logger log = LoggerFactory.getLogger(StalePaymentScheduler.class);

    private final PaymentLedger ledger;
    private final Duration staleAfter;

    public StalePaymentScheduler(PaymentLedger ledger, @Value("${payment.stale-after:1m}") Duration staleAfter) {
        this.ledger = ledger;
        this.staleAfter = staleAfter;
    }

    @Scheduled(fixedDelayString = "${payment.stale-check-interval:15s}")
    public void releaseStalePayments() {
        int released = ledger.releaseStale(Instant.now().minus(staleAfter));
        if (released > 0) {
            log.warn("{} paiement(s) interrompu(s) de nouveau payable(s)", released);
        }
    }
}
