package com.stadiumrush.ticket.messaging;

import com.stadiumrush.ticket.domain.Ticket;
import com.stadiumrush.ticket.domain.TicketService;
import com.stadiumrush.ticket.domain.TicketService.IssueCommand;
import com.stadiumrush.ticket.domain.TicketService.IssueResult;
import com.stadiumrush.ticket.domain.TicketStatus;
import com.stadiumrush.ticket.messaging.TicketEvents.BookingConfirmed;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class BookingConfirmedListenerTest {

    private final TicketService service = mock(TicketService.class);
    private final TicketEventPublisher publisher = mock(TicketEventPublisher.class);
    private final JsonMapper json = JsonMapper.builder().build();
    private final BookingConfirmedListener listener = new BookingConfirmedListener(service, publisher, json);

    @Test
    void issuesAndPublishesOncePerConfirmedBooking() {
        UUID reservationId = UUID.randomUUID();
        Ticket ticket = new Ticket();
        ticket.setId(UUID.randomUUID());
        ticket.setTicketCode("SR-12345678");
        ticket.setReservationId(reservationId);
        ticket.setMatchId(1L);
        ticket.setSeatId(101L);
        ticket.setUserId("demo-client");
        ticket.setSectionCode("A");
        ticket.setSeatLabel("A12");
        ticket.setQrCode("SR:SR-12345678:" + ticket.getId());
        ticket.setStatus(TicketStatus.VALID);
        ticket.setIssuedAt(Instant.now());

        when(service.existsForReservation(reservationId)).thenReturn(false, true);
        when(service.issue(any(IssueCommand.class))).thenReturn(new IssueResult(ticket, true));

        String payload = json.writeValueAsString(new BookingConfirmed(
                reservationId, 1L, 101L, "A12", "A", "demo-client",
                new BigDecimal("35.00"), "EUR", "PAY-123", LocalDateTime.now()));

        listener.onBookingConfirmed(payload);
        listener.onBookingConfirmed(payload);

        verify(service).issue(any(IssueCommand.class));
        verify(publisher).ticketIssued(ticket);
        verify(publisher, never()).ticketIssued(null);
    }
}
