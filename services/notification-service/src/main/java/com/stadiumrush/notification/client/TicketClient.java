package com.stadiumrush.notification.client;

import com.stadiumrush.notification.dto.MatchResponse;
import com.stadiumrush.notification.dto.TicketResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

@Component
public class TicketClient {
    private final RestClient matches;
    private final RestClient tickets;

    public TicketClient(@Value("${notification.matches-url}") String matchesUrl,
                        @Value("${notification.tickets-url}") String ticketsUrl) {
        matches = HttpClients.create(matchesUrl);
        tickets = HttpClients.create(ticketsUrl);
    }

    public MatchResponse[] getMatches(String token) {
        MatchResponse[] result = matches.get().uri("/matches")
                .headers(headers -> headers.setBearerAuth(token))
                .retrieve().body(MatchResponse[].class);
        return result == null ? new MatchResponse[0] : result;
    }

    public TicketResponse[] getTickets(long matchId, String token) {
        TicketResponse[] result = tickets.get().uri("/tickets/match/{id}", matchId)
                .headers(headers -> headers.setBearerAuth(token))
                .retrieve().body(TicketResponse[].class);
        return result == null ? new TicketResponse[0] : result;
    }
}
