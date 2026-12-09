package com.stadiumrush.payment.domain;

import java.time.Duration;
import java.util.concurrent.atomic.AtomicReference;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** The simulated bank. The scenario is kept in memory and resets to the configured default on restart. */
@Component
public class PaymentSimulator {

    private final AtomicReference<SimulationScenario> scenario;
    private final Duration slowDelay;

    PaymentSimulator(@Value("${stadiumrush.payment.default-scenario:SUCCESS}") SimulationScenario defaultScenario,
                     @Value("${stadiumrush.payment.slow-response-delay:6s}") Duration slowDelay) {
        this.scenario = new AtomicReference<>(defaultScenario);
        this.slowDelay = slowDelay;
    }

    public SimulationScenario scenario() {
        return scenario.get();
    }

    public void setScenario(SimulationScenario value) {
        scenario.set(value);
    }

    /** Answers like a bank would. SLOW_RESPONSE succeeds, but only after the caller's timeout. */
    public PaymentStatus process(SimulationScenario scenario) {
        return switch (scenario) {
            case SUCCESS -> PaymentStatus.SUCCEEDED;
            case REFUSAL -> PaymentStatus.REFUSED;
            case SLOW_RESPONSE -> {
                try {
                    Thread.sleep(slowDelay);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
                yield PaymentStatus.SUCCEEDED;
            }
        };
    }
}
