package com.stadiumrush.payment.messaging;

import com.stadiumrush.payment.domain.Payment;
import com.stadiumrush.payment.domain.PaymentExceptions.PaymentNotFoundException;
import com.stadiumrush.payment.domain.PaymentRepository;
import com.stadiumrush.payment.domain.PaymentService;
import com.stadiumrush.payment.domain.PaymentStatus;
import com.stadiumrush.payment.domain.SimulationScenario;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.kafka.core.KafkaTemplate;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@SuppressWarnings("unchecked")
class PaymentMessagingTest {

    private final JsonMapper json = JsonMapper.builder().build();
    private final PaymentRepository payments = mock(PaymentRepository.class);
    private final KafkaTemplate<String, String> kafka = mock(KafkaTemplate.class);
    private final PaymentService service = mock(PaymentService.class);
    private final Payment payment = new Payment(UUID.randomUUID(), "key", "client-1", 1L, 10L,
            new BigDecimal("35.00"), "EUR");

    @BeforeEach
    void setUp() {
        when(payments.findTop50ByStatusInAndEventPublishedAtIsNullOrderByUpdatedAt(any()))
                .thenReturn(List.of(payment));
    }

    @Test
    void publishesResultThenMarksItPublished() {
        complete(PaymentStatus.SUCCEEDED);
        when(kafka.send(anyString(), anyString(), anyString())).thenReturn(CompletableFuture.completedFuture(null));

        new PaymentEventPublisher(payments, kafka, json).publishPendingResults();

        ArgumentCaptor<String> message = ArgumentCaptor.forClass(String.class);
        verify(kafka).send(eq("payment-completed"), eq(payment.getReservationId().toString()), message.capture());
        JsonNode event = json.readTree(message.getValue());
        assertThat(event.get("reservationId").asString()).isEqualTo(payment.getReservationId().toString());
        assertThat(event.get("paymentReference").asString()).isEqualTo(payment.getReference());
        verify(payments).markEventPublished(eq(payment.getId()), any());
    }

    @Test
    void keepsResultForLaterWhenKafkaIsDown() {
        complete(PaymentStatus.REFUSED);
        when(kafka.send(anyString(), anyString(), anyString()))
                .thenReturn(CompletableFuture.failedFuture(new IllegalStateException("Kafka arrêté")));

        new PaymentEventPublisher(payments, kafka, json).publishPendingResults();

        verify(kafka).send(eq("payment-failed"), anyString(), anyString());
        verify(payments, never()).markEventPublished(any(), any());
    }

    @Test
    void refundListenerDelegatesAndIgnoresUnknownReservation() {
        UUID reservationId = UUID.randomUUID();
        String message = """
                {"reservationId":"%s","matchId":1,"seatId":10,"customerId":"client-1","paymentReference":"PAY-1",
                 "amount":35.00,"currency":"EUR","reason":"Blocage expiré"}
                """.formatted(reservationId);
        RefundRequestedListener listener = new RefundRequestedListener(service, json);

        listener.onRefundRequested(message);
        verify(service).refund(reservationId, "Blocage expiré");

        doThrow(new PaymentNotFoundException("Aucun paiement")).when(service).refund(any(), any());
        assertThatCode(() -> listener.onRefundRequested(message)).doesNotThrowAnyException();
    }

    private void complete(PaymentStatus result) {
        UUID attemptId = payment.startAttempt(SimulationScenario.SUCCESS).getId();
        payment.completeAttempt(attemptId, result, "Résultat");
    }
}
