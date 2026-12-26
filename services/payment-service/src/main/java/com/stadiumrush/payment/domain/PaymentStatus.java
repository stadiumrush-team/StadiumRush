package com.stadiumrush.payment.domain;

// Cycle de vie d'un paiement (et résultat de chaque tentative)
public enum PaymentStatus {
    PENDING,      // Demande envoyée à la banque simulée, réponse attendue
    TO_VERIFY,    // Réponse lente : le résultat arrivera plus tard
    SUCCEEDED,    // Débité une seule fois
    REFUSED,      // Refusé par la banque : définitif
    UNAVAILABLE,  // Banque en panne : rien n'a été débité, une nouvelle tentative est possible
    REFUNDED;     // Débité puis remboursé (paiement arrivé après l'expiration du blocage)

    public boolean isInProgress() {
        return this == PENDING || this == TO_VERIFY;
    }
}
