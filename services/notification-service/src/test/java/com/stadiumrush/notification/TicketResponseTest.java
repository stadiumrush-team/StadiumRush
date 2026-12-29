package com.stadiumrush.notification;

import com.stadiumrush.notification.dto.TicketResponse;

import java.time.Instant;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class TicketResponseTest {
    @Test
    void onlyImportsValidTicketsFromTheConfiguredStartTime() {
        Instant start = Instant.parse("2026-12-01T00:00:00Z");
        assertTrue(new TicketResponse("u", "SR1", "VALID", start).eligible(start));
        assertFalse(new TicketResponse("u", "SR2", "VALID", start.minusSeconds(1)).eligible(start));
        assertFalse(new TicketResponse("u", "SR3", "CANCELLED", start).eligible(start));
        assertFalse(new TicketResponse("u", "SR4", "USED", start).eligible(start));
        assertFalse(new TicketResponse("", "SR5", "VALID", start).eligible(start));
    }
}
