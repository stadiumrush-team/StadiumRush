package com.stadiumrush.notification.scheduler;

import com.stadiumrush.notification.client.KeycloakClient;
import com.stadiumrush.notification.client.TicketClient;
import com.stadiumrush.notification.dto.MatchResponse;
import com.stadiumrush.notification.dto.TicketResponse;
import com.stadiumrush.notification.messaging.TicketPublisher;
import com.stadiumrush.notification.model.TicketIssued;
import com.stadiumrush.notification.repository.NotificationRepository;
import java.time.Instant;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "notification.import-enabled", havingValue = "true")
public class TicketImportScheduler {
    private static final Logger log = LoggerFactory.getLogger(TicketImportScheduler.class);
    private final Instant since;
    private final KeycloakClient keycloak;
    private final TicketClient tickets;
    private final NotificationRepository notifications;
    private final TicketPublisher publisher;

    public TicketImportScheduler(@Value("${notification.import-since}") String since,
                                 KeycloakClient keycloak, TicketClient tickets,
                                 NotificationRepository notifications, TicketPublisher publisher) {
        this.since = Instant.parse(since);
        this.keycloak = keycloak;
        this.tickets = tickets;
        this.notifications = notifications;
        this.publisher = publisher;
    }

    @Scheduled(fixedDelayString = "${notification.import-ms:60000}")
    public void importTickets() {
        try {
            String token = keycloak.token();
            for (MatchResponse match : tickets.getMatches(token)) {
                importMatch(match.id(), token);
            }
        } catch (RuntimeException failure) {
            log.warn("Cannot start ticket import ({})", failure.getClass().getSimpleName());
        }
    }

    private void importMatch(long matchId, String token) {
        try {
            for (TicketResponse ticket : tickets.getTickets(matchId, token)) {
                if (ticket.eligible(since) && !notifications.existsById(ticket.ticketCode())) {
                    publisher.publish(new TicketIssued(ticket.userId(), ticket.ticketCode()));
                }
            }
        } catch (RuntimeException failure) {
            log.warn("Cannot import tickets for match {} ({})", matchId, failure.getClass().getSimpleName());
        }
    }
}
