package com.stadiumrush.payment.domain;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.concurrent.atomic.AtomicReference;

// Banque simulée (F05) : succès, refus, réponse lente ou panne
@Component
public class BankSimulator {

    private final Duration slowDelay;
    private final AtomicReference<SimulationScenario> defaultScenario;

    public BankSimulator(
            @Value("${payment.simulation.slow-delay:8s}") Duration slowDelay,
            @Value("${payment.simulation.default-scenario:SUCCESS}") SimulationScenario defaultScenario) {
        this.slowDelay = slowDelay;
        this.defaultScenario = new AtomicReference<>(defaultScenario);
    }

    public BankAnswer debit(SimulationScenario scenario) {
        return switch (scenario) {
            case SUCCESS -> new BankAnswer(PaymentStatus.SUCCEEDED, "Paiement accepté");
            case REFUSED -> new BankAnswer(PaymentStatus.REFUSED, "Paiement refusé par la banque");
            case FAILURE -> new BankAnswer(PaymentStatus.UNAVAILABLE, "La banque ne répond pas, aucun débit effectué");
            case SLOW -> {
                try {
                    Thread.sleep(slowDelay);
                    yield new BankAnswer(PaymentStatus.SUCCEEDED, "Paiement accepté après vérification");
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    yield new BankAnswer(PaymentStatus.UNAVAILABLE, "Paiement interrompu, aucun débit effectué");
                }
            }
        };
    }

    public SimulationScenario getDefaultScenario() {
        return defaultScenario.get();
    }

    public void setDefaultScenario(SimulationScenario scenario) {
        defaultScenario.set(scenario);
    }

    public record BankAnswer(PaymentStatus result, String message) {
    }
}
