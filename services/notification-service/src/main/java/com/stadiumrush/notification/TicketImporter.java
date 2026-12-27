package com.stadiumrush.notification;

import com.stadiumrush.notification.repository.NotificationRepository;
import com.stadiumrush.notification.model.TicketIssued;
import java.time.Instant;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.json.JsonMapper;

@Component
@ConditionalOnProperty(name = "notification.import-enabled", havingValue = "true")
class TicketImporter {
    private static final Logger log = LoggerFactory.getLogger(TicketImporter.class);
    private final JsonMapper json = JsonMapper.builder().build();
    private final RestClient matches;
    private final RestClient tickets;
    private final Instant since;
    private final RecipientLookup identity;
    private final NotificationRepository notifications;
    private final RabbitTemplate rabbit;

    TicketImporter(@Value("${notification.matches-url}") String matchesUrl,
                   @Value("${notification.tickets-url}") String ticketsUrl,
                   @Value("${notification.import-since}") String since,
                   RecipientLookup identity, NotificationRepository notifications, RabbitTemplate rabbit) {
        this.matches = RecipientLookup.http(matchesUrl);
        this.tickets = RecipientLookup.http(ticketsUrl);
        this.since = Instant.parse(since);
        this.identity = identity;
        this.notifications = notifications;
        this.rabbit = rabbit;
    }

    @Scheduled(fixedDelayString = "${notification.import-ms:60000}")
    void importTickets() {
        try {
            String token = identity.token();
            var all = matches.get().uri("/matches").headers(h -> h.setBearerAuth(token))
                    .retrieve().body(Match[].class);
            if (all == null) return;
            for (Match match : all) {
                try {
                    var issued = tickets.get().uri("/tickets/match/{id}", match.id())
                            .headers(h -> h.setBearerAuth(token)).retrieve().body(Ticket[].class);
                    if (issued == null) continue;
                    for (Ticket ticket : issued) {
                        if (ticket.eligible(since) && !notifications.exists(ticket.ticketCode())) {
                            var event = new TicketIssued(ticket.userId(), ticket.ticketCode());
                            rabbit.convertAndSend("stadiumrush.events", "ticket.issued", json.writeValueAsString(event));
                        }
                    }
                } catch (RuntimeException failure) {
                    log.warn("Cannot import tickets for match {} ({})", match.id(), failure.getClass().getSimpleName());
                }
            }
        } catch (RuntimeException failure) {
            log.warn("Cannot start ticket import ({})", failure.getClass().getSimpleName());
        }
    }

    record Match(long id) {}
    record Ticket(String userId, String ticketCode, String status, Instant issuedAt) {
        boolean eligible(Instant since) {
            return "VALID".equals(status) && issuedAt != null && !issuedAt.isBefore(since)
                    && userId != null && !userId.isBlank() && ticketCode != null && !ticketCode.isBlank();
        }
    }
}
