package com.stadiumrush.notification.dto;

import java.time.Instant;

public record TicketResponse(String userId, String ticketCode, String status, Instant issuedAt) {
    public boolean eligible(Instant since) {
        if (!"VALID".equals(status) || issuedAt == null || issuedAt.isBefore(since)) {
            return false;
        }
        return userId != null && !userId.isBlank() && ticketCode != null && !ticketCode.isBlank();
    }
}
