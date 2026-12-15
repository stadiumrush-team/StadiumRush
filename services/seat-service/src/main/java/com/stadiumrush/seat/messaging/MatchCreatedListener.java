package com.stadiumrush.seat.messaging;

import com.stadiumrush.seat.domain.SeatService;
import com.stadiumrush.seat.domain.SeatService.SectionLayout;
import com.stadiumrush.seat.messaging.SeatEvents.MatchCreated;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

// Prépare automatiquement les places quand le Match Service publie « match créé ».
// Actif seulement si seat.kafka.enabled=true.
@Component
@ConditionalOnProperty(name = "seat.kafka.enabled", havingValue = "true")
public class MatchCreatedListener {

    private static final Logger log = LoggerFactory.getLogger(MatchCreatedListener.class);

    private final SeatService service;
    private final SeatEventPublisher publisher;
    private final JsonMapper json;

    public MatchCreatedListener(SeatService service, SeatEventPublisher publisher, JsonMapper json) {
        this.service = service;
        this.publisher = publisher;
        this.json = json;
    }

    @KafkaListener(topics = SeatTopics.MATCH_CREATED, groupId = "seat-service")
    public void onMatchCreated(String message) {
        MatchCreated event = json.readValue(message, MatchCreated.class);
        // Le même événement peut arriver deux fois : si les places existent déjà, on ne fait rien
        if (service.isPrepared(event.matchId())) {
            log.info("Places du match {} déjà préparées, événement ignoré", event.matchId());
            return;
        }
        int created = service.prepareSeats(event.matchId(), event.sections().stream()
                .map(s -> new SectionLayout(s.code(), s.rowCount(), s.seatsPerRow()))
                .toList()).size();
        log.info("{} places créées pour le match {}", created, event.matchId());
        publisher.seatsPrepared(event.matchId(), created);
    }
}
