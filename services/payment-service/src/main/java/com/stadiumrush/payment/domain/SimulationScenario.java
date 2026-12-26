package com.stadiumrush.payment.domain;

import java.util.Locale;

// Scénarios de paiement simulé (F05), avec les mêmes noms que le frontend
public enum SimulationScenario {
    SUCCESS,
    REFUSED,
    SLOW,
    FAILURE;

    // Accepte aussi les noms du diagramme de classes (REFUSAL, SLOW_RESPONSE)
    public static SimulationScenario parse(String value) {
        String name = value.trim().toUpperCase(Locale.ROOT);
        return switch (name) {
            case "REFUSAL" -> REFUSED;
            case "SLOW_RESPONSE" -> SLOW;
            default -> {
                try {
                    yield valueOf(name);
                } catch (IllegalArgumentException e) {
                    throw new IllegalArgumentException("Scénario de paiement inconnu : " + value);
                }
            }
        };
    }
}
