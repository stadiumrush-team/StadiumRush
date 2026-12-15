package com.stadiumrush.seat.messaging;

import com.stadiumrush.seat.domain.MatchSeat;
import com.stadiumrush.seat.messaging.SeatEvents.SeatReleased;
import com.stadiumrush.seat.messaging.SeatEvents.SeatsPrepared;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

import java.util.UUID;

// Publie les événements des places sur Kafka. Actif seulement si seat.kafka.enabled=true.
@Component
@ConditionalOnProperty(name = "seat.kafka.enabled", havingValue = "true")
public class SeatEventPublisher {

    private final KafkaTemplate<String, String> kafka;
    private final JsonMapper json;

    public SeatEventPublisher(KafkaTemplate<String, String> kafka, JsonMapper json) {
        this.kafka = kafka;
        this.json = json;
    }

    public void seatsPrepared(Long matchId, int createdSeats) {
        send(SeatTopics.SEATS_PREPARED, matchId, new SeatsPrepared(matchId, createdSeats));
    }

    public void seatReleased(MatchSeat seat, UUID reservationId) {
        send(SeatTopics.SEAT_RELEASED, seat.getMatchId(), new SeatReleased(seat.getMatchId(), seat.getId(), reservationId));
    }

    private void send(String topic, Long matchId, Object event) {
        kafka.send(topic, matchId.toString(), json.writeValueAsString(event));
    }
}
