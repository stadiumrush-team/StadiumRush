package com.stadiumrush.seat.messaging;

import java.util.UUID;

import org.apache.kafka.clients.admin.NewTopic;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.stadiumrush.common.events.MatchCreated;
import com.stadiumrush.common.events.SeatReleased;
import com.stadiumrush.common.events.SeatsPrepared;
import com.stadiumrush.common.events.Topics;
import com.stadiumrush.seat.domain.ProcessedEventRepository;
import com.stadiumrush.seat.domain.SeatService;

@Component
public class SeatEvents {

    private static final Logger log = LoggerFactory.getLogger(SeatEvents.class);

    private final SeatService seats;
    private final ProcessedEventRepository processed;
    private final KafkaTemplate<String, Object> kafka;

    SeatEvents(SeatService seats, ProcessedEventRepository processed, KafkaTemplate<String, Object> kafka) {
        this.seats = seats;
        this.processed = processed;
        this.kafka = kafka;
    }

    /** UC « préparer les places » triggered by the « match créé » event. */
    @KafkaListener(topics = Topics.MATCH_CREATED)
    @Transactional
    public void onMatchCreated(MatchCreated event) {
        if (!processed.markProcessed(event.eventId(), "seat-service")) {
            return;
        }
        publishPrepared(event.matchId(), seats.prepare(event));
    }

    public void publishPrepared(Long matchId, int created) {
        if (created > 0) {
            log.info("{} places créées pour le match {}", created, matchId);
            kafka.send(Topics.SEATS_PREPARED, matchId.toString(), new SeatsPrepared(UUID.randomUUID(), matchId, created));
        }
    }

    @Scheduled(fixedDelayString = "${stadiumrush.seat-lock.release-interval:15s}")
    @Transactional
    public void releaseExpiredLocks() {
        for (SeatService.ReleasedSeat r : seats.releaseExpired()) {
            log.info("Blocage expiré : place {} libérée (réservation {})", r.seatId(), r.reservationId());
            kafka.send(Topics.SEAT_RELEASED, r.matchId().toString(),
                    new SeatReleased(UUID.randomUUID(), r.matchId(), r.seatId(), r.reservationId()));
        }
    }

    @Configuration
    static class TopicConfig {
        @Bean
        NewTopic seatsPreparedTopic() {
            return TopicBuilder.name(Topics.SEATS_PREPARED).partitions(1).replicas(1).build();
        }

        @Bean
        NewTopic seatReleasedTopic() {
            return TopicBuilder.name(Topics.SEAT_RELEASED).partitions(1).replicas(1).build();
        }
    }
}
