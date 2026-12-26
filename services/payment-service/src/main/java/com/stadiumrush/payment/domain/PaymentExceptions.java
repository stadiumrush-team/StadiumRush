package com.stadiumrush.payment.domain;

public final class PaymentExceptions {

    private PaymentExceptions() {
    }

    public static class PaymentNotFoundException extends RuntimeException {
        public PaymentNotFoundException(String message) {
            super(message);
        }
    }

    public static class PaymentAccessDeniedException extends RuntimeException {
        public PaymentAccessDeniedException(String message) {
            super(message);
        }
    }

    // La demande contredit un paiement déjà enregistré (autre montant, clé déjà utilisée)
    public static class PaymentConflictException extends RuntimeException {
        public PaymentConflictException(String message) {
            super(message);
        }
    }
}
