package com.stadiumrush.ticket.domain;

public final class TicketExceptions {

    private TicketExceptions() {
    }

    public static class TicketNotFoundException extends RuntimeException {
        public TicketNotFoundException(String message) {
            super(message);
        }
    }

    public static class TicketAlreadyUsedException extends RuntimeException {
        public TicketAlreadyUsedException(String message) {
            super(message);
        }
    }

    public static class TicketAccessDeniedException extends RuntimeException {
        public TicketAccessDeniedException(String message) {
            super(message);
        }
    }
}
