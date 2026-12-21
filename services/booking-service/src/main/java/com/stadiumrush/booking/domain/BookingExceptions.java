package com.stadiumrush.booking.domain;

public final class BookingExceptions {

    private BookingExceptions() {
    }

    public static class BookingNotFoundException extends RuntimeException {
        public BookingNotFoundException(String message) {
            super(message);
        }
    }

    public static class BookingConflictException extends RuntimeException {
        public BookingConflictException(String message) {
            super(message);
        }
    }

    public static class BookingAccessDeniedException extends RuntimeException {
        public BookingAccessDeniedException(String message) {
            super(message);
        }
    }

    public static class ExternalServiceUnavailableException extends RuntimeException {
        public ExternalServiceUnavailableException(String message, Throwable cause) {
            super(message, cause);
        }

        public ExternalServiceUnavailableException(String message) {
            super(message);
        }
    }
}
