# StadiumRush

Billetterie de matchs en microservices : Spring Boot 4, Spring Cloud, Kafka, PostgreSQL, Keycloak et Angular.

## Lancer le projet

Prérequis : Docker avec Compose. Java 21 et Maven seulement pour développer hors Docker.

```bash
cp .env.example .env          # mots de passe de développement
docker compose up --build     # le premier build télécharge les dépendances Maven
```

### Données de démo

Au premier démarrage, la base se remplit toute seule (mettre `DEMO_DATA=false` dans `.env` pour partir de bases vides) :

- **Match Service** charge 6 vrais stades (Mohammed V, Prince Moulay Abdellah, Ibn Batouta, Grand Stade de Marrakech, Adrar, Complexe sportif de Fès) avec leurs tribunes, et 12 matchs de Botola Pro datés autour d'aujourd'hui : 2 terminés, 2 ventes fermées, 6 en vente (dont le derby Raja CA - Wydad AC) et 2 brouillons. Les tarifs vont de 30 MAD (virage) à 500 MAD (tribune présidentielle du derby). Les tribunes gardent peu de places (150 à 280 par match) pour que le plan reste lisible.
- **Seat Service** reçoit l'événement « match créé » et prépare les places de chaque match.
- **demo-seeder** (`infrastructure/demo/seed_bookings.py`) rejoue ensuite le vrai parcours via la Gateway avec les comptes de démo : 12 réservations payées (donc 12 billets et 12 emails dans MailHog), 1 paiement refusé et 1 place bloquée sans paiement, qui expire après 5 minutes. Il ne fait rien si des réservations existent déjà. Hors Docker : `python3 infrastructure/demo/seed_bookings.py`.

| Composant | URL locale | Rôle |
|---|---|---|
| API Gateway | http://localhost:8080 | Point d'entrée unique, vérifie le JWT Keycloak |
| Keycloak | http://localhost:8180 | Comptes et rôles (console : `admin` / `admin`) |
| MailHog | http://localhost:8025 | Emails de confirmation envoyés |
| Eureka | http://localhost:8761 | Services enregistrés |
| Config Server | http://localhost:8888 | Configuration centralisée (`config-repo`) |
| PostgreSQL | localhost:5432 | Une base par service |
| Kafka | localhost:9094 | Accès depuis l'IDE (les conteneurs utilisent `kafka:9092`) |

### Services métier

| Service | Port | Swagger | Routes Gateway |
|---|---:|---|---|
| match-service | 8081 | http://localhost:8081/swagger-ui.html | `/matches`, `/stadiums` |
| seat-service | 8082 | http://localhost:8082/swagger-ui.html | `/seats` |
| booking-service | 8083 | http://localhost:8083/swagger-ui.html | `/bookings` |
| payment-service | 8084 | http://localhost:8084/swagger-ui.html | `/payments` |
| ticket-service | 8085 | http://localhost:8085/swagger-ui.html | `/tickets` |
| notification-service | 8086 | http://localhost:8086/swagger-ui.html | `/notifications` |

Les endpoints `/internal/**` servent aux appels entre services (OpenFeign). La Gateway ne les expose pas.

## Comptes de test

Le realm `stadiumrush` est importé au démarrage depuis `infrastructure/keycloak/stadiumrush-realm.json`.

| Utilisateur | Mot de passe | Rôles |
|---|---|---|
| `client` | `client` | CLIENT |
| `client2` | `client2` | CLIENT (pour tester les conflits) |
| `yassine`, `salma`, `mehdi`, `imane`, `othmane` | identique au nom | CLIENT (clients de démo) |
| `admin` | `admin` | ADMIN, CLIENT |

## Essayer le parcours complet

```bash
# Jeton du client (client public stadiumrush-frontend)
TOKEN=$(curl -s -d "client_id=stadiumrush-frontend&grant_type=password&username=client&password=client" \
  http://localhost:8180/realms/stadiumrush/protocol/openid-connect/token | jq -r .access_token)

curl http://localhost:8080/matches                      # public
curl "http://localhost:8080/seats?matchId=1"            # plan du stade, public

# Réserver : la place est bloquée 5 minutes (409 si elle vient d'être prise)
curl -X POST http://localhost:8080/bookings -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" -d '{"matchId":1,"seatId":5}'

# Payer, puis consulter le billet. L'email arrive dans MailHog.
curl -X POST http://localhost:8080/bookings/<reservationId>/pay -H "Authorization: Bearer $TOKEN"
curl http://localhost:8080/tickets/me -H "Authorization: Bearer $TOKEN"
```

Un administrateur choisit le comportement de la banque simulée :

```bash
curl -X PUT http://localhost:8080/payments/simulation -H "Authorization: Bearer $ADMIN_TOKEN" \
  -H "Content-Type: application/json" -d '{"scenario":"REFUSAL"}'   # SUCCESS, REFUSAL ou SLOW_RESPONSE
```

Avec `SLOW_RESPONSE`, Booking Service abandonne après 3 secondes (Resilience4J) et répond « Paiement en cours de vérification ». Le paiement réussit plus tard et la réservation est confirmée par Kafka.

## Architecture

```
Angular ──► API Gateway ──► match / seat / booking / payment / ticket / notification
              │ JWT                │ OpenFeign entre services, Eureka pour les trouver
           Keycloak                ▼
                           Kafka (événements) ──► PostgreSQL (une base par service)
```

Événements Kafka (un topic par type, contrats dans `services/common`) :

| Topic | Publié par | Consommé par |
|---|---|---|
| `match.created` | match | seat (prépare les places) |
| `seat.prepared` | seat | match (`seatsPrepared = true`) |
| `seat.released` | seat (blocage expiré) | booking (réservation `EXPIRED`) |
| `payment.succeeded` | payment | booking (confirme la place) |
| `payment.refused` | payment | booking (libère la place) |
| `booking.confirmed` | booking, via outbox | ticket (émet le billet) |
| `booking.refund-requested` | booking, via outbox | payment (remboursement simulé) |
| `ticket.issued` | ticket | notification (email) |

Chaque consommateur garde les identifiants des événements déjà traités (`ProcessedEvent`) : un événement reçu deux fois n'a qu'un effet.

### Règles déjà en place

- RG02 : verrouillage optimiste (`@Version`) sur la place. Deux réservations simultanées : une obtient la place, l'autre reçoit 409.
- RG05 : un scheduler libère les places dont le blocage de 5 minutes a expiré.
- RG06 : on ne réserve que si les ventes sont ouvertes et dans la période de vente.
- RG07 : fermer les ventes n'annule pas les blocages déjà accordés.
- RG08, RG10 : seule la réservation qui détient un blocage valide peut acheter la place.
- RG09 : un paiement arrivé après l'expiration du blocage déclenche un remboursement simulé.
- RG11 : le montant vient du tarif de la section côté backend, jamais du client.
- RG12 : paiement idempotent (clé unique), un seul billet par réservation.
- RG13 : un email en échec est retenté (3 fois) et peut être relancé par un administrateur, sans toucher à la vente.

### Reste à faire

- Rapport de ventes avec Spring Batch (aujourd'hui calculé à la demande).
- Reprise des opérations incomplètes après redémarrage (paiements restés « à vérifier »).
- Retry Resilience4J sur le paiement, en plus du timeout et du circuit breaker.
- Brancher le frontend Angular sur la Gateway et Keycloak.
- Tests d'intégration (Testcontainers).

## Développer hors Docker

```bash
docker compose up -d postgres kafka keycloak mailhog
mvn -B -ntp verify
export POSTGRES_PASSWORD=stadiumrush
java -jar infrastructure/config-service/target/config-service.jar
java -jar infrastructure/discovery-service/target/discovery-service.jar
java -jar services/match-service/target/match-service.jar   # puis les autres services et la Gateway
```

Les valeurs par défaut pointent vers localhost. La configuration de chaque service est dans `infrastructure/config-service/src/main/resources/config-repo/`.
