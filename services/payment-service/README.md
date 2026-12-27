# Payment Service (`payment-service`)

Service de paiement simulé de **StadiumRush** (port `8084`, base `payment_db`).

## Fonctionnalités couvertes

- **Paiement simulé (`F05`)** : `booking-service` demande le débit, avec un montant fixé par le backend. Le résultat dépend du scénario choisi.
- **Jamais deux débits** : un seul paiement par réservation (contraintes uniques en base et `@Version`). Une demande répétée ou simultanée renvoie le paiement existant.
- **Reprise** : après une panne de la banque ou un redémarrage du service pendant un paiement, rien n'est débité et le client peut réessayer. Un refus est définitif.
- **Remboursement (`F06`)** : un paiement réussi après l'expiration du blocage est remboursé une seule fois.

## Scénarios de simulation

| Scénario | Effet | Réponse de `/payments/charge` |
|---|---|---|
| `SUCCESS` | Paiement accepté | `200`, `SUCCEEDED` |
| `REFUSED` (ou `REFUSAL`) | Refus de la banque | `200`, `REFUSED` |
| `SLOW` (ou `SLOW_RESPONSE`) | Accepté après 8 s, donc après le timeout de 5 s de `booking-service` | `200`, `SUCCEEDED` (`202`, `TO_VERIFY` si on redemande entre-temps) |
| `FAILURE` | Banque en panne, aucun débit | `503`, `UNAVAILABLE` |

Sans scénario dans la demande, le scénario par défaut choisi par l'administrateur s'applique (`SUCCESS` au démarrage).

## Endpoints REST

| Méthode | Chemin | Rôle | Description |
|---|---|---|---|
| `POST` | `/payments/charge` | Inter-services | Débite une réservation (`Idempotency-Key` supporté). Non exposé par le Gateway, clé `X-Internal-Key` obligatoire |
| `GET` | `/payments/me` | `CLIENT`/`FAN`/`ADMIN` | Paiements du client connecté |
| `GET` | `/payments/{id}` | Propriétaire / `ADMIN` | Résultat d'un paiement |
| `GET` | `/payments/reservation/{reservationId}` | Propriétaire / `ADMIN` | Paiement d'une réservation |
| `GET` | `/payments/admin?status=PENDING,TO_VERIFY` | `ADMIN` | Paiements et tentatives, filtre par statut facultatif |
| `GET` | `/payments/admin/refunds` | `ADMIN` | Remboursements simulés |
| `GET` / `PUT` | `/payments/admin/scenario` | `ADMIN` | Lire ou changer le scénario par défaut |

## Événements Kafka

Actifs si `PAYMENT_KAFKA_ENABLED=true`.

- **Publiés** : `payment-completed` et `payment-failed`, lus par `booking-service`. Un résultat non publié est renvoyé dès que Kafka répond.
- **Consommé** : `booking-refund-requested`, publié par `booking-service`.

Sans Kafka, un paiement lent est confirmé quand le client relance le paiement, et les remboursements ne sont pas traités.

## Lancer en local

1. Créer la base `payment_db` (utilisateur `stadiumrush`).
2. Lancer `config-service` et `discovery-service`, puis ce service.
3. Sans Keycloak : `PAYMENT_SECURITY_ENABLED=false`, le client est alors lu dans l'en-tête `X-User-Id`.

## Lancer les tests

```bash
mvn -B -ntp verify -pl services/payment-service
```
