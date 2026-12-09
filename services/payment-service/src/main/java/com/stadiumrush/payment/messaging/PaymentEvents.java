package com.stadiumrush.payment.messaging;

import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.stadiumrush.common.events.RefundRequested;
import com.stadiumrush.common.events.Topics;
import com.stadiumrush.payment.domain.PaymentService;
import com.stadiumrush.payment.domain.ProcessedEventRepository;

@Component
class PaymentEvents {

    private final PaymentService payments;
    private final ProcessedEventRepository processed;

    PaymentEvents(PaymentService payments, ProcessedEventRepository processed) {
        this.payments = payments;
        this.processed = processed;
    }

    @KafkaListener(topics = Topics.REFUND_REQUESTED)
    @Transactional
    void onRefundRequested(RefundRequested event) {
        if (processed.markProcessed(event.eventId(), "payment-service")) {
            payments.refund(event.paymentId(), event.reservationId(), event.reason());
        }
    }

    @Configuration
    static class TopicConfig {
        @Bean
        NewTopic paymentSucceededTopic() {
            return TopicBuilder.name(Topics.PAYMENT_SUCCEEDED).partitions(1).replicas(1).build();
        }

        @Bean
        NewTopic paymentRefusedTopic() {
            return TopicBuilder.name(Topics.PAYMENT_REFUSED).partitions(1).replicas(1).build();
        }
    }
}
