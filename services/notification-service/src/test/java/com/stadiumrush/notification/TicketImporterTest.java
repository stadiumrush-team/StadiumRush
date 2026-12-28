package com.stadiumrush.notification;

import java.time.Instant;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class TicketImporterTest {
    @Test
    void onlyImportsValidTicketsFromTheConfiguredStartTime() {
        Instant start = Instant.parse("2026-12-01T00:00:00Z");
        assertTrue(new TicketImporter.Ticket("u", "SR1", "VALID", start).eligible(start));
        assertFalse(new TicketImporter.Ticket("u", "SR2", "VALID", start.minusSeconds(1)).eligible(start));
        assertFalse(new TicketImporter.Ticket("u", "SR3", "CANCELLED", start).eligible(start));
        assertFalse(new TicketImporter.Ticket("u", "SR4", "USED", start).eligible(start));
        assertFalse(new TicketImporter.Ticket("", "SR5", "VALID", start).eligible(start));
    }
}
