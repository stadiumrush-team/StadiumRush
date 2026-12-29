package com.stadiumrush.ticket.domain;

import com.stadiumrush.ticket.domain.TicketExceptions.TicketAccessDeniedException;
import com.stadiumrush.ticket.domain.TicketExceptions.TicketAlreadyUsedException;
import com.stadiumrush.ticket.domain.TicketExceptions.WrongMatchException;
import com.stadiumrush.ticket.domain.TicketService.IssueCommand;
import com.stadiumrush.ticket.domain.TicketService.IssueResult;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
class TicketServiceTest {

    @Autowired
    private TicketService service;

    @Test
    void issueIsIdempotentPerReservation() {
        UUID reservationId = UUID.randomUUID();
        IssueCommand command = new IssueCommand(
                reservationId,
                1L,
                101L,
                "client-1",
                "A",
                "A",
                12,
                "A12",
                "Paris SG",
                "Marseille",
                "Parc des Princes",
                LocalDateTime.of(2026, 1, 16, 20, 45),
                new BigDecimal("35.00"),
                "EUR");

        IssueResult first = service.issue(command);
        IssueResult second = service.issue(command);

        assertTrue(first.created());
        assertFalse(second.created());
        assertEquals(first.ticket().getId(), second.ticket().getId());
        assertEquals(first.ticket().getTicketCode(), second.ticket().getTicketCode());
        assertEquals(first.ticket().getQrCode(), second.ticket().getQrCode());
        assertEquals(TicketStatus.VALID, first.ticket().getStatus());
        assertEquals("A12", first.ticket().getSeatLabel());
    }

    @Test
    void validateTransitionsValidToUsedAndRejectsSecondScan() {
        UUID reservationId = UUID.randomUUID();
        IssueResult issued = service.issue(new IssueCommand(
                reservationId, 2L, 104L, "client-2", "A", null, null, "A15",
                "Lyon", "Lille", "Groupama Stadium", null, new BigDecimal("25.00"), "EUR"));

        Ticket validated = service.validate(issued.ticket().getQrCode());
        assertEquals(TicketStatus.USED, validated.getStatus());
        assertNotNull(validated.getValidatedAt());

        assertThrows(TicketAlreadyUsedException.class,
                () -> service.validate(issued.ticket().getTicketCode()));
    }

    @Test
    void refusesATicketOfAnotherMatchWithoutUsingIt() {
        Ticket ticket = service.issue(new IssueCommand(
                UUID.randomUUID(), 2L, 105L, "client-2", "A", null, null, "A16",
                "Raja", "Wydad", "Stade Mohammed V", null, new BigDecimal("150.00"), "MAD")).ticket();

        assertThrows(WrongMatchException.class, () -> service.validate(ticket.getQrCode(), 3L));
        assertEquals(TicketStatus.USED, service.validate(ticket.getQrCode(), 2L).getStatus());
    }

    @Test
    void getAuthorizedRejectsDifferentUserUnlessAdmin() {
        UUID reservationId = UUID.randomUUID();
        Ticket ticket = service.issue(new IssueCommand(
                reservationId, 1L, 101L, "owner-1", "A", null, null, "A12",
                null, null, null, null, new BigDecimal("35.00"), "EUR")).ticket();

        assertThrows(TicketAccessDeniedException.class,
                () -> service.getAuthorized(ticket.getId(), "other-user", false));

        Ticket asAdmin = service.getAuthorized(ticket.getId(), "admin-1", true);
        assertEquals(ticket.getId(), asAdmin.getId());
    }
}
