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

    // Billet valide, mais présenté à l'entrée d'un autre match
    public static class WrongMatchException extends RuntimeException {
        public WrongMatchException(String message) {
            super(message);
        }
    }

    // La réservation n'est pas confirmée : aucun billet ne peut être émis
    public static class BookingNotConfirmedException extends RuntimeException {
        public BookingNotConfirmedException(String message) {
            super(message);
        }
    }

    public static class BookingServiceUnavailableException extends RuntimeException {
        public BookingServiceUnavailableException(String message, Throwable cause) {
            super(message, cause);
        }
    }

    public static class TicketAccessDeniedException extends RuntimeException {
        public TicketAccessDeniedException(String message) {
            super(message);
        }
    }
}
