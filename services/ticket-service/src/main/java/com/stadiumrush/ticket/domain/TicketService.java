package com.stadiumrush.ticket.domain;

import java.util.List;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.stadiumrush.common.events.BookingConfirmed;
import com.stadiumrush.common.events.TicketIssued;
import com.stadiumrush.common.events.Topics;
import com.stadiumrush.common.security.CurrentUser;
import com.stadiumrush.common.web.NotFoundException;
import com.stadiumrush.ticket.client.CatalogClients;

@Service
public class TicketService {

    private static final Logger log = LoggerFactory.getLogger(TicketService.class);

    private final TicketRepository tickets;
    private final CatalogClients.MatchClient matches;
    private final CatalogClients.SeatClient seats;
    private final KafkaTemplate<String, Object> kafka;

    TicketService(TicketRepository tickets, CatalogClients.MatchClient matches, CatalogClients.SeatClient seats,
                  KafkaTemplate<String, Object> kafka) {
        this.tickets = tickets;
        this.matches = matches;
        this.seats = seats;
        this.kafka = kafka;
    }

    /** UC « Générer le billet »: one ticket per reservation, even if the event arrives twice (RG12). */
    @Transactional
    public Ticket issue(BookingConfirmed event) {
        var existing = tickets.findByReservationId(event.reservationId());
        if (existing.isPresent()) {
            return existing.get();
        }
        CatalogClients.MatchSummary match = matches.summary(event.matchId());
        CatalogClients.SeatInfo seat = seats.get(event.seatId());
        Ticket ticket = tickets.save(new Ticket(event.reservationId(), event.clientId(), event.matchId(),
                event.seatId(), match.matchLabel(), match.stadiumName(), seat.label()));
        kafka.send(Topics.TICKET_ISSUED, ticket.getId().toString(),
                new TicketIssued(UUID.randomUUID(), ticket.getId(), ticket.getTicketCode(), ticket.getReservationId(),
                        event.clientEmail(), ticket.getMatchLabel(), ticket.getStadiumName(), ticket.getSeatLabel(),
                        ticket.getIssuedAt()));
        log.info("Billet {} émis pour la réservation {}", ticket.getTicketCode(), event.reservationId());
        return ticket;
    }

    @Transactional(readOnly = true)
    public List<Ticket> mine(CurrentUser user) {
        return tickets.findByClientIdOrderByIssuedAtDesc(user.id());
    }

    @Transactional(readOnly = true)
    public Ticket get(CurrentUser user, UUID id) {
        Ticket t = tickets.findById(id).orElseThrow(() -> new NotFoundException("Billet introuvable : " + id));
        if (!user.admin() && !t.getClientId().equals(user.id())) {
            throw new AccessDeniedException("Ce billet appartient à un autre client");
        }
        return t;
    }

    @Transactional(readOnly = true)
    public List<Ticket> byMatch(Long matchId) {
        return matchId == null ? tickets.findAllByOrderByIssuedAtDesc() : tickets.findByMatchIdOrderByIssuedAtDesc(matchId);
    }
}
