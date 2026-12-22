package com.stadiumrush.booking.domain;

// Cycle de vie d'une réservation
public enum BookingStatus {
    PENDING_PAYMENT,  // Place bloquée 5 minutes, en attente de paiement
    CONFIRMED,        // Paiement réussi et place vendue
    PAYMENT_FAILED,   // Paiement refusé : place libérée immédiatement
    EXPIRED,          // Blocage expiré avant la confirmation : place libérée
    CANCELLED,        // Réservation annulée par le client : place libérée
    REFUND_REQUIRED   // Paiement réussi après expiration du blocage : place non vendue, remboursement requis (F06)
}
