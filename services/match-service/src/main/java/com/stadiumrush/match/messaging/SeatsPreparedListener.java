package com.stadiumrush.match.messaging;

import com.stadiumrush.match.domain.MatchService;
import com.stadiumrush.match.messaging.MatchEvents.SeatsPrepared;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

// Note que les places d'un match sont prêtes quand le Seat Service publie « seats-prepared ».
// Actif seulement si match.kafka.enabled=true.
@Component
@ConditionalOnProperty(name = "match.kafka.enabled", havingValue = "true")
public class SeatsPreparedListener {

    private static final Logger log = LoggerFactory.getLogger(SeatsPreparedListener.class);

    private final MatchService service;
    private final JsonMapper json;

    public SeatsPreparedListener(MatchService service, JsonMapper json) {
        this.service = service;
        this.json = json;
    }

    @KafkaListener(topics = MatchEvents.SEATS_PREPARED, groupId = "match-service")
    public void onSeatsPrepared(String message) {
        SeatsPrepared event = json.readValue(message, SeatsPrepared.class);
        if (service.markSeatsPrepared(event.matchId())) {
            log.info("{} places prêtes pour le match {}", event.createdSeats(), event.matchId());
        } else {
            log.warn("Événement seats-prepared ignoré : match {} introuvable", event.matchId());
        }
    }
}
