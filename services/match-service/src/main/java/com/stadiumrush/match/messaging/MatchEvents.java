package com.stadiumrush.match.messaging;

import java.util.UUID;

import org.apache.kafka.clients.admin.NewTopic;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.stadiumrush.common.events.MatchCreated;
import com.stadiumrush.common.events.SeatsPrepared;
import com.stadiumrush.common.events.Topics;
import com.stadiumrush.match.domain.Match;
import com.stadiumrush.match.domain.MatchRepository;

@Component
public class MatchEvents {

    private static final Logger log = LoggerFactory.getLogger(MatchEvents.class);

    private final KafkaTemplate<String, Object> kafka;
    private final MatchRepository matches;

    MatchEvents(KafkaTemplate<String, Object> kafka, MatchRepository matches) {
        this.kafka = kafka;
        this.matches = matches;
    }

    public void publishMatchCreated(Match match) {
        kafka.send(Topics.MATCH_CREATED, match.getId().toString(), layoutOf(match));
    }

    public static MatchCreated layoutOf(Match match) {
        return new MatchCreated(UUID.randomUUID(), match.getId(), match.getStadium().getName(),
                match.getStadium().getSections().stream()
                        .map(s -> new MatchCreated.SectionLayout(s.getCode(), s.getCategory(), s.getRowCount(),
                                s.getSeatsPerRow()))
                        .toList());
    }

    /** Idempotent: marking seats as prepared twice changes nothing. */
    @KafkaListener(topics = Topics.SEATS_PREPARED)
    @Transactional
    public void onSeatsPrepared(SeatsPrepared event) {
        matches.findById(event.matchId()).ifPresent(match -> {
            match.markSeatsPrepared();
            log.info("{} places prêtes pour le match {}", event.seatCount(), match.getId());
        });
    }

    @Configuration
    static class TopicConfig {
        @Bean
        NewTopic matchCreatedTopic() {
            return TopicBuilder.name(Topics.MATCH_CREATED).partitions(1).replicas(1).build();
        }
    }
}
