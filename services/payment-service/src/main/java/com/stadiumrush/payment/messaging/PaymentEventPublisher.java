package com.stadiumrush.payment.messaging;

import com.stadiumrush.payment.domain.Payment;
import com.stadiumrush.payment.domain.PaymentRepository;
import com.stadiumrush.payment.domain.PaymentStatus;
import com.stadiumrush.payment.messaging.PaymentEvents.PaymentCompleted;
import com.stadiumrush.payment.messaging.PaymentEvents.PaymentFailed;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

import java.time.Instant;
import java.util.EnumSet;
import java.util.concurrent.TimeUnit;

// Publie les résultats de paiement. Actif seulement si payment.kafka.enabled=true.
// Les paiements non publiés sont relus en base : un Kafka arrêté ne ralentit pas le client et ne perd aucun
// résultat. Un événement peut être envoyé deux fois, Booking Service l'accepte.
@Component
@ConditionalOnProperty(name = "payment.kafka.enabled", havingValue = "true")
public class PaymentEventPublisher {

    private static final Logger log = LoggerFactory.getLogger(PaymentEventPublisher.class);

    private final PaymentRepository payments;
    private final KafkaTemplate<String, String> kafka;
    private final JsonMapper json;

    public PaymentEventPublisher(PaymentRepository payments, KafkaTemplate<String, String> kafka, JsonMapper json) {
        this.payments = payments;
        this.kafka = kafka;
        this.json = json;
    }

    @Scheduled(fixedDelayString = "${payment.kafka.publish-interval:1s}")
    public void publishPendingResults() {
        for (Payment payment : payments.findTop50ByStatusInAndEventPublishedAtIsNullOrderByUpdatedAt(
                EnumSet.of(PaymentStatus.SUCCEEDED, PaymentStatus.REFUSED))) {
            try {
                publish(payment);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return;
            } catch (Exception e) {
                log.warn("Résultat du paiement {} non publié, nouvel essai prévu : {}",
                        payment.getReference(), e.getMessage());
                return;
            }
            payments.markEventPublished(payment.getId(), Instant.now());
        }
    }

    private void publish(Payment payment) throws Exception {
        boolean succeeded = payment.getStatus() == PaymentStatus.SUCCEEDED;
        String topic = succeeded ? PaymentTopics.PAYMENT_COMPLETED : PaymentTopics.PAYMENT_FAILED;
        Object event = succeeded
                ? new PaymentCompleted(payment.getReservationId(), payment.getReference(),
                        payment.getAmount(), payment.getCurrency())
                : new PaymentFailed(payment.getReservationId(), payment.getReference(), payment.getMessage());
        kafka.send(topic, payment.getReservationId().toString(), json.writeValueAsString(event))
                .get(10, TimeUnit.SECONDS);
    }
}
