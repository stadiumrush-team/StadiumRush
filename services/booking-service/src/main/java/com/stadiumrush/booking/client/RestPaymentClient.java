package com.stadiumrush.booking.client;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.client.circuitbreaker.CircuitBreakerFactory;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;

import java.time.Duration;
import java.util.Map;
import java.util.concurrent.TimeoutException;

// Implémentation REST du PaymentClient protégée par Circuit Breaker Resilience4j
@Component
public class RestPaymentClient implements PaymentClient {

    private static final Logger log = LoggerFactory.getLogger(RestPaymentClient.class);

    private final RestClient restClient;
    private final CircuitBreakerFactory<?, ?> circuitBreakerFactory;
    private final String chargePath;

    public RestPaymentClient(
            @Value("${booking.payment-service.url:http://localhost:8084}") String baseUrl,
            @Value("${booking.payment-service.charge-path:/payments/charge}") String chargePath,
            @Value("${booking.payment-service.timeout:5s}") Duration timeout,
            @Value("${internal.api-key}") String internalApiKey,
            CircuitBreakerFactory<?, ?> circuitBreakerFactory) {
        this.chargePath = chargePath;
        this.circuitBreakerFactory = circuitBreakerFactory;
        var factory = new org.springframework.http.client.SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(timeout);
        factory.setReadTimeout(timeout);
        this.restClient = RestClient.builder()
                .baseUrl(baseUrl)
                .defaultHeader("X-Internal-Key", internalApiKey)
                .requestFactory(factory)
                .build();
    }

    @Override
    public PaymentResult charge(PaymentChargeRequest request) {
        return circuitBreakerFactory.create("payment-service").run(
                () -> executeCharge(request),
                throwable -> {
                    log.warn("Paiement indisponible pour la réservation {} : {}",
                            request.reservationId(), throwable.getMessage());
                    // Sans réponse à temps, le paiement a pu aboutir : il est à vérifier, pas refusé
                    return new PaymentResult(PaymentOutcome.UNAVAILABLE, null, throwable instanceof TimeoutException
                            ? "La banque n'a pas encore répondu : votre paiement est à vérifier. Ne payez pas une seconde fois."
                            : "Le service de paiement est temporairement indisponible. Vous pouvez réessayer tant que votre blocage est actif.");
                });
    }

    private PaymentResult executeCharge(PaymentChargeRequest request) {
        try {
            @SuppressWarnings("unchecked")
            Map<String, Object> body = restClient.post()
                    .uri(chargePath)
                    .contentType(MediaType.APPLICATION_JSON)
                    // Garantit l'idempotence côté paiement : jamais deux débits pour la même réservation
                    .header("Idempotency-Key", request.reservationId().toString())
                    .body(request)
                    .retrieve()
                    .body(Map.class);

            if (body == null) {
                return new PaymentResult(PaymentOutcome.UNAVAILABLE, null, "Réponse vide du service de paiement");
            }
            String status = String.valueOf(body.getOrDefault("status", "REFUSED")).toUpperCase();
            String reference = body.get("reference") != null ? String.valueOf(body.get("reference")) : null;
            String message = body.get("message") != null ? String.valueOf(body.get("message")) : null;

            return switch (status) {
                case "SUCCEEDED", "SUCCESS", "PAID", "APPROVED" ->
                        new PaymentResult(PaymentOutcome.SUCCEEDED, reference, message);
                case "REFUSED", "FAILED", "DECLINED", "REJECTED" ->
                        new PaymentResult(PaymentOutcome.REFUSED, reference,
                                message != null ? message : "Paiement refusé par la banque");
                default -> new PaymentResult(PaymentOutcome.UNAVAILABLE, reference,
                        message != null ? message : "Statut de paiement inattendu : " + status);
            };
        } catch (HttpClientErrorException.Unauthorized | HttpClientErrorException.Forbidden e) {
            // Clé interne absente ou différente : rien n'a été débité, ce n'est pas un refus de la banque
            throw e;
        } catch (HttpClientErrorException e) {
            log.info("Paiement refusé (HTTP {}) pour la réservation {}",
                    e.getStatusCode().value(), request.reservationId());
            return new PaymentResult(PaymentOutcome.REFUSED, null, "Paiement refusé : " + e.getStatusText());
        }
    }
}
