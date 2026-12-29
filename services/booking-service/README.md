# Booking Service (`booking-service`)

Service de réservation de **StadiumRush** (port `8083`, base `booking_db`).
Responsable : **Hamza El Kalbi**.

## Fonctionnalités couvertes

- **Création d'une réservation (`F04`)** : vérifie l'ouverture des ventes auprès de `match-service`, récupère le tarif serveur (jamais depuis le navigateur), bloque la place 5 minutes via OpenFeign sur `seat-service` (`POST /internal/seats/{seatId}/lock`), puis persiste la réservation avec `idempotencyKey`.
- **Compensation** : si l'enregistrement échoue après le verrouillage, le service libère immédiatement la place dans `seat-service`.
- **Paiement et résilience (`F05`)** : appelle `payment-service` hors transaction DB, protégé par un Circuit Breaker **Resilience4j** (timeout, fallback, en-tête `Idempotency-Key` égal à `reservationId`).
- **Confirmation et gestion des échecs (`F06`)** :
  - Succès → `seat-service /confirm` → statut `CONFIRMED` + événement Kafka `booking-confirmed`.
  - Refus → statut `PAYMENT_FAILED` + libération immédiate de la place (`seat-service /release`) + événement `booking-cancelled`.
  - Service indisponible ou réponse trop lente → `503 Service Unavailable` (le paiement reste « à vérifier », jamais refusé), réservation maintenue `PENDING_PAYMENT` tant que le blocage est actif.
  - Paiement réussi après expiration du blocage (`409` côté `seat-service` ou `lockExpiresAt` dépassé) → statut `REFUND_REQUIRED` + événement `booking-refund-requested` (aucune double vente).
- **Expiration automatique (`F06`)** : écoute l'événement Kafka `seat-released` et dispose d'un scheduler de sécurité (`booking.expiry-interval`, 15s par défaut).
- **Sécurité** : JWT Keycloak (rôles `CLIENT`, `ADMIN`), contrôle strict de propriété (un client ne voit/modifie que ses réservations). Les routes `/internal/**` exigent la clé partagée `INTERNAL_API_KEY`, envoyée dans l'en-tête `X-Internal-Key`. Désactivable en dev local via `BOOKING_SECURITY_ENABLED=false`.

## Endpoints REST

| Méthode | Chemin | Rôle | Description |
|---|---|---|---|
| `POST` | `/bookings` | `CLIENT` (refusé à un `ADMIN`) | Crée une réservation et bloque la place 5 min (`Idempotency-Key` supporté) |
| `GET` | `/bookings/me` | `CLIENT`/`ADMIN` | Liste les réservations du client connecté |
| `GET` | `/bookings/{id}` | Propriétaire / `ADMIN` | Détail avec `remainingSeconds` calculé côté serveur |
| `POST` | `/bookings/{id}/pay` | Propriétaire `CLIENT` | Lance le paiement (`scenario` optionnel : `SUCCESS`, `REFUSED`, `FAILURE`) |
| `POST` | `/bookings/{id}/cancel` | Propriétaire / `ADMIN` | Annule une réservation en attente et libère la place |
| `GET` | `/bookings/admin?matchId=&status=&page=&size=` | `ADMIN` | Toutes les réservations, par page, filtre par match et par état |
| `GET` | `/bookings/admin/sales` | `ADMIN` | Montant vendu et nombre de réservations par état, pour chaque match |
| `GET` | `/internal/bookings?matchId={id}` | Inter-services | Réservations d'un match (rapport de ventes) |
| `GET` | `/internal/bookings/{id}` | Inter-services | Détail interne |
| `POST` | `/internal/bookings/{id}/confirm` | Inter-services | Confirmation idempotente après paiement |
| `POST` | `/internal/bookings/{id}/fail` | Inter-services | Échec idempotent de paiement et libération de place |

## Événements Kafka

- **Consommés** (si `booking.kafka.enabled=true`) :
  - `seat-released` (`matchId`, `seatId`, `reservationId`) — émis par `seat-service`
  - `payment-completed` (`reservationId`, `paymentReference`, `amount`, `currency`)
  - `payment-failed` (`reservationId`, `paymentReference`, `reason`)
- **Publiés** :
  - `booking-confirmed` → pour `ticket-service` et `notification-service`
  - `booking-cancelled` → annulation, refus de paiement ou expiration
  - `booking-refund-requested` → paiement reçu après expiration (`F06`)

## Lancer les tests

```bash
mvn -B -ntp verify -pl services/booking-service
```

## Notes d'intégration équipe

- **API Gateway** : route `/bookings/**` → `lb://booking-service` ajoutée dans `config-repo/api-gateway.yml`.
- **PostgreSQL** : créer la base `booking_db` (utilisateur `stadiumrush`).
- **Frontend Angular** : lancer `npm start` dans `frontend/` (les appels passent par l'API Gateway, `http://localhost:8080`, voir `proxy.conf.json`). Si un service ne répond pas, l'interface l'indique : elle n'affiche jamais de données inventées.
