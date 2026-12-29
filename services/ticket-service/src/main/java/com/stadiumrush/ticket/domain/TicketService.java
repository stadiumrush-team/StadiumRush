package com.stadiumrush.ticket.domain;

import com.stadiumrush.ticket.client.BookingServiceClient;
import com.stadiumrush.ticket.client.BookingServiceClient.BookingResponse;
import com.stadiumrush.ticket.client.MatchServiceClient;
import com.stadiumrush.ticket.client.MatchServiceClient.MatchSummaryResponse;
import com.stadiumrush.ticket.domain.TicketExceptions.BookingNotConfirmedException;
import com.stadiumrush.ticket.domain.TicketExceptions.BookingServiceUnavailableException;
import com.stadiumrush.ticket.domain.TicketExceptions.TicketAccessDeniedException;
import com.stadiumrush.ticket.domain.TicketExceptions.TicketAlreadyUsedException;
import com.stadiumrush.ticket.domain.TicketExceptions.TicketNotFoundException;
import com.stadiumrush.ticket.domain.TicketExceptions.WrongMatchException;
import feign.FeignException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

@Service
public class TicketService {

    private static final Logger log = LoggerFactory.getLogger(TicketService.class);
    private static final DateTimeFormatter SCAN_TIME =
            DateTimeFormatter.ofPattern("dd/MM/yyyy 'à' HH:mm").withZone(ZoneId.systemDefault());

    private final TicketRepository repository;
    private final ObjectProvider<MatchServiceClient> matchClientProvider;
    private final BookingServiceClient bookingClient;

    public TicketService(TicketRepository repository, ObjectProvider<MatchServiceClient> matchClientProvider,
                         BookingServiceClient bookingClient) {
        this.repository = repository;
        this.matchClientProvider = matchClientProvider;
        this.bookingClient = bookingClient;
    }

    public boolean existsForReservation(UUID reservationId) {
        return repository.existsByReservationId(reservationId);
    }

    public Ticket get(UUID id) {
        return repository.findById(id)
                .orElseThrow(() -> new TicketNotFoundException("Billet introuvable"));
    }

    public Ticket getAuthorized(UUID id, String requesterId, boolean isAdmin) {
        Ticket ticket = get(id);
        if (!isAdmin && !ticket.getUserId().equals(requesterId)) {
            throw new TicketAccessDeniedException("Accès refusé à ce billet");
        }
        return ticket;
    }

    public Ticket getByReservationAuthorized(UUID reservationId, String requesterId, boolean isAdmin) {
        Ticket ticket = repository.findByReservationId(reservationId)
                .orElseThrow(() -> new TicketNotFoundException("Aucun billet émis pour cette réservation"));
        if (!isAdmin && !ticket.getUserId().equals(requesterId)) {
            throw new TicketAccessDeniedException("Accès refusé à ce billet");
        }
        return ticket;
    }

    public List<Ticket> listByUser(String userId) {
        return repository.findByUserIdOrderByIssuedAtDesc(userId);
    }

    public List<Ticket> listByMatch(Long matchId) {
        return repository.findByMatchIdOrderByIssuedAtDesc(matchId);
    }

    // Demande HTTP : le billet est émis seulement pour une réservation confirmée du demandeur (F07).
    // Place, prix et propriétaire viennent de booking-service, jamais de la requête.
    public IssueResult issueForBooking(UUID reservationId, String requesterId, boolean isAdmin) {
        BookingResponse booking = fetchBooking(reservationId);
        if (!isAdmin && !booking.customerId().equals(requesterId)) {
            throw new TicketAccessDeniedException("Accès refusé à cette réservation");
        }
        if (!"CONFIRMED".equals(booking.status())) {
            throw new BookingNotConfirmedException("La réservation n'est pas confirmée, aucun billet ne peut être émis");
        }
        return issue(new IssueCommand(booking.id(), booking.matchId(), booking.seatId(), booking.customerId(),
                booking.sectionCode(), null, null, booking.seatLabel(), null, null, null, null,
                booking.amount(), booking.currency()));
    }

    private BookingResponse fetchBooking(UUID reservationId) {
        try {
            return bookingClient.getBooking(reservationId);
        } catch (FeignException.NotFound e) {
            throw new TicketNotFoundException("Réservation introuvable : " + reservationId);
        } catch (FeignException e) {
            throw new BookingServiceUnavailableException(
                    "Le service de réservation est temporairement indisponible", e);
        }
    }

    // Un seul billet par réservation (RG12) : un second appel renvoie le billet déjà émis
    @Transactional
    public IssueResult issue(IssueCommand command) {
        return repository.findByReservationId(command.reservationId())
                .map(existing -> new IssueResult(existing, false))
                .orElseGet(() -> persistNew(command));
    }

    // Contrôle à l'entrée (F10) : un billet valide passe à USED, un second scan est refusé
    @Transactional
    public Ticket validate(String codeOrQr) {
        return validate(codeOrQr, null);
    }

    // matchId : le match contrôlé à cette entrée. Le billet d'un autre match est refusé sans être utilisé.
    @Transactional
    public Ticket validate(String codeOrQr, Long matchId) {
        if (codeOrQr == null || codeOrQr.isBlank()) {
            throw new TicketNotFoundException("Code billet invalide");
        }
        String normalized = codeOrQr.trim();
        Ticket ticket = repository.findByQrCodeOrTicketCode(normalized, normalized.toUpperCase(Locale.ROOT))
                .orElseThrow(() -> new TicketNotFoundException("Billet introuvable pour ce QR code"));

        if (matchId != null && !matchId.equals(ticket.getMatchId())) {
            throw new WrongMatchException("Ce billet est pour un autre match : " + ticket.getMatchLabel());
        }
        if (ticket.getStatus() == TicketStatus.USED) {
            throw new TicketAlreadyUsedException("Billet déjà utilisé le " + SCAN_TIME.format(ticket.getValidatedAt()));
        }
        if (ticket.getStatus() == TicketStatus.CANCELLED) {
            throw new TicketAlreadyUsedException("Billet annulé et invalide");
        }

        ticket.setStatus(TicketStatus.USED);
        ticket.setValidatedAt(Instant.now());
        return repository.save(ticket);
    }

    private IssueResult persistNew(IssueCommand command) {
        Ticket ticket = new Ticket();
        UUID id = UUID.randomUUID();
        String shortCode = "SR-" + id.toString().substring(0, 8).toUpperCase(Locale.ROOT);
        ticket.setId(id);
        ticket.setTicketCode(shortCode);
        ticket.setReservationId(command.reservationId());
        ticket.setMatchId(command.matchId());
        ticket.setSeatId(command.seatId());
        ticket.setUserId(command.userId());
        ticket.setSectionCode(resolveSectionCode(command));
        ticket.setRowLabel(command.rowLabel());
        ticket.setSeatNumber(command.seatNumber());
        ticket.setSeatLabel(resolveSeatLabel(command));
        ticket.setQrCode("SR:" + shortCode + ":" + id);
        ticket.setStatus(TicketStatus.VALID);
        ticket.setIssuedAt(Instant.now());
        ticket.setPrice(command.price());
        ticket.setCurrency(command.currency() == null || command.currency().isBlank() ? "EUR" : command.currency());

        applyMatchMetadata(ticket, command);

        try {
            return new IssueResult(repository.saveAndFlush(ticket), true);
        } catch (DataIntegrityViolationException e) {
            Ticket existing = repository.findByReservationId(command.reservationId())
                    .orElseThrow(() -> e);
            return new IssueResult(existing, false);
        }
    }

    private void applyMatchMetadata(Ticket ticket, IssueCommand command) {
        String homeTeam = command.homeTeam();
        String awayTeam = command.awayTeam();
        String stadiumName = command.stadiumName();
        LocalDateTime kickoff = command.kickoff();

        if (homeTeam == null || homeTeam.isBlank() || stadiumName == null || stadiumName.isBlank()) {
            MatchSummaryResponse match = fetchMatchSafely(command.matchId());
            if (match != null) {
                if (homeTeam == null || homeTeam.isBlank()) homeTeam = match.homeTeam();
                if (awayTeam == null || awayTeam.isBlank()) awayTeam = match.awayTeam();
                if (stadiumName == null || stadiumName.isBlank()) stadiumName = match.stadiumName();
                if (kickoff == null) kickoff = match.kickoff();
            }
        }

        ticket.setHomeTeam(homeTeam);
        ticket.setAwayTeam(awayTeam);
        ticket.setStadiumName(stadiumName);
        ticket.setKickoff(kickoff);
    }

    private MatchSummaryResponse fetchMatchSafely(Long matchId) {
        MatchServiceClient client = matchClientProvider.getIfAvailable();
        if (client == null || matchId == null) {
            return null;
        }
        try {
            return client.getMatch(matchId);
        } catch (Exception ex) {
            log.debug("Impossible d'enrichir le billet avec match-service pour le match {} : {}", matchId, ex.getMessage());
            return null;
        }
    }

    private String resolveSectionCode(IssueCommand command) {
        if (command.sectionCode() != null && !command.sectionCode().isBlank()) {
            return command.sectionCode();
        }
        return "GENERAL";
    }

    private String resolveSeatLabel(IssueCommand command) {
        if (command.seatLabel() != null && !command.seatLabel().isBlank()) {
            return command.seatLabel();
        }
        if (command.sectionCode() != null && command.rowLabel() != null && command.seatNumber() != null) {
            return command.sectionCode() + command.rowLabel() + command.seatNumber();
        }
        return command.seatId() != null ? "Place " + command.seatId() : "Place";
    }

    public record IssueCommand(
            UUID reservationId,
            Long matchId,
            Long seatId,
            String userId,
            String sectionCode,
            String rowLabel,
            Integer seatNumber,
            String seatLabel,
            String homeTeam,
            String awayTeam,
            String stadiumName,
            LocalDateTime kickoff,
            BigDecimal price,
            String currency) {
    }

    public record IssueResult(Ticket ticket, boolean created) {
    }
}
