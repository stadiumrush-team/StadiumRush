package com.stadiumrush.notification.model;

public record TicketIssued(String userId, String ticketNumber) {
    public boolean isValid() {
        return validField(userId) && validField(ticketNumber);
    }

    private boolean validField(String value) {
        return value != null && !value.isBlank() && value.length() <= 150;
    }
}
