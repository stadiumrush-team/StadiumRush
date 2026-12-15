package com.stadiumrush.match.messaging;

import com.stadiumrush.match.domain.Match;
import com.stadiumrush.match.domain.Section;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

import java.util.List;

// Publie les événements du Match Service dans Kafka
@Component
public class MatchEventPublisher {

    private final KafkaTemplate<String, String> kafka;
    private final JsonMapper json;

    public MatchEventPublisher(KafkaTemplate<String, String> kafka, JsonMapper json) {
        this.kafka = kafka;
        this.json = json;
    }

    public void matchCreated(Match match, List<Section> sections) {
        MatchEvents.MatchCreated event = new MatchEvents.MatchCreated(
                match.getId(),
                sections.stream()
                        .map(s -> new MatchEvents.SectionInfo(s.getCode(), s.getRowCount(), s.getSeatsPerRow()))
                        .toList());
        kafka.send(MatchEvents.MATCH_CREATED, String.valueOf(match.getId()), json.writeValueAsString(event));
    }
}