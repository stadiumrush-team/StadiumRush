# Notification Service

Java 21, Maven, Kafka, RabbitMQ, Keycloak and SMTP. Run one instance with its own persistent H2 data directory.
Build this service separately from the root Maven project.

## Where settings come from

Start Config Server before Notification. The local `src/main/resources/application.yml`
names this service and points to Config Server. The server returns shared settings plus
`infrastructure/config-service/src/main/resources/config-repo/notification-service.yml`.
Rebuild Config Server after adding this file because it packages the settings inside its JAR.
Check `http://localhost:8888/notification-service/default` for both file names.

The default address is `http://localhost:8888` for Java and `http://config-service:8888`
inside Compose. Set `CONFIG_SERVER_URL` to override it. The Config Server must be reachable
from the Notification network. If running it on the host with Docker Desktop, use
`http://host.docker.internal:8888`. The optional second import loads local Docker secrets.
Keep passwords out of Config Server. Tests disable remote configuration.

## Connect purchases to email

Run the team backend with its JWT security enabled. Booking must receive the buyer's
Keycloak access token. Its customer ID must equal the user ID in the same Keycloak realm.
A ticket displayed only by the Angular demo cannot trigger an email.

| Process | Environment |
| --- | --- |
| Booking Service | `BOOKING_KAFKA_ENABLED=true` for automatic issue after confirmation |
| Ticket Service | `TICKET_KAFKA_ENABLED=true` for both automatic and HTTP ticket issue |
| Notification Service | `NOTIFICATION_KAFKA_ENABLED=true` (default) |
| All three | `KAFKA_BOOTSTRAP_SERVERS=kafka:9092` on the same Docker network |

Use an address reachable from each process. Start Kafka and RabbitMQ first.
The team's root Compose file does not start all business services. Setting an option
in Notification's .env cannot enable publishing in Ticket. Restart the affected services
after changing their environment. Keep the optional HTTP scan off for this setup.

Ticket publishes `ticket-issued` to Kafka. Only trusted producers should write to that topic.
The first run of consumer group `stadiumrush-notifications` reads retained events, so use a
fresh test topic or a local SMTP inbox for demos. Keep the delivery database between runs.
`messaging/TicketEventListener` takes only `customerId` and `ticketCode`.
`TicketPublisher` sends them as `userId` and `ticketNumber` to RabbitMQ and waits for confirmation.
The email address always comes from Keycloak. For RabbitMQ alone set `NOTIFICATION_KAFKA_ENABLED=false`.

## Follow one ticket through the code

1. `messaging/TicketListener` reads a RabbitMQ message such as ticket SR-001 for customer 42.
2. `service/NotificationService.register` asks `repository/NotificationRepository` to save it once.
3. `scheduler/DeliveryScheduler` calls `NotificationService.deliverPending` every five seconds.
4. `client/KeycloakClient` looks up the customer's verified address. `service/EmailService` sends the email.
5. The repository marks the notification as sent or saves a retry time.

The `model` folder contains the ticket message and notification data. The `dto` folder describes
the JSON returned by other services. RabbitMQ queue names and bindings live in `config/RabbitQueues`.

When the optional importer is enabled, `scheduler/TicketImportScheduler` uses `client/TicketClient`
to read Match and Ticket, then `messaging/TicketPublisher` sends the message for step 1.

## Check that the app responds

Open http://localhost:8086/notifications/health or change the port with `NOTIFICATION_PORT`.
`controller/NotificationController` returns `{"status":"UP"}` when HTTP is responding.
This check does not test RabbitMQ, Keycloak or email delivery. Only RabbitMQ starts the confirmation flow.

## HTTP endpoints

The Gateway routes `/notifications/**` here (`NOTIFICATION_URL`, default http://localhost:8086).
Every endpoint except the health check needs a Keycloak token. `KEYCLOAK_ISSUER_URI` is the realm
address found in the tokens, `KEYCLOAK_URL` the address this service uses to reach Keycloak.

| Request | Role | Result |
|---|---|---|
| `GET /notifications/me` | `CLIENT` or `ADMIN` | Delivery state of the caller's own ticket emails |
| `GET /notifications/admin` | `ADMIN` | The 200 most recent deliveries with their last error |
| `GET /notifications/admin/{ticketNumber}/attempts` | `ADMIN` | Every attempt with its time and error |
| `POST /notifications/admin/{ticketNumber}/retry` | `ADMIN` | 202 and a new attempt within seconds, or 409 if already sent |

A delivery is `PENDING` before its first attempt, `SENT` once the mail server accepted it and
`FAILED` while retries continue. The error is `NO_VERIFIED_EMAIL` or the name of the exception.

## Run Notification with Docker Compose

Run these commands inside `services/notification-service`. This Compose file starts only
Notification. Config Server, RabbitMQ and Keycloak must already be running on the same Docker network.
Set `NOTIFICATION_NETWORK` to that network and use the container names in the host settings.

1. Copy `.env.example` to `.env` once. Fill in the RabbitMQ password and Keycloak client secret.
   For Keycloak 26.8.2 add the default client scope `kc-admin-api` and the service account
   role `realm-management/view-users`. Customers need a verified address.
2. Set `SMTP_USERNAME` and `NOTIFICATION_MAIL_FROM` to your sender address.
   Put the Gmail app password without spaces in `SMTP_PASSWORD`. Keep this local file private.
   Git and the Docker build ignore it. Compose mounts passwords as files under `/run/secrets`.
3. Build and start the service. The image contains the JAR built by Maven.

```powershell
mvn clean verify
docker compose up -d --build --wait
docker compose ps
```

After changing credentials, run `docker compose up -d --force-recreate --wait`.
The named volume keeps delivery history between restarts. To stop Notification, use
`docker compose down`. This setup listens to RabbitMQ. The HTTP importer is off by default.

## Run directly with Maven

1. Start Keycloak at http://localhost:8180 with realm `stadiumrush`. Create a confidential client
   `notification-service` with service accounts enabled. Give its service account the
   `realm-management/view-users` role for user lookup. Keep the secret outside Git.
2. Use a local SMTP inbox on port 1025. For authenticated submission set `SMTP_HOST`,
   `SMTP_PORT`, `SMTP_AUTH=true`, `SMTP_TLS=true`, `SMTP_USERNAME`, `SMTP_PASSWORD`
   and `NOTIFICATION_MAIL_FROM`. Use HTTPS for non-local Keycloak and service URLs.
3. From the repository root in PowerShell, with the RabbitMQ Compose file on this branch:

```powershell
$env:RABBITMQ_PASSWORD = Read-Host "Local RabbitMQ password" -MaskInput
$env:KEYCLOAK_CLIENT_SECRET = Read-Host "Notification client secret" -MaskInput
docker compose -f compose.rabbitmq.yaml up -d --wait
Set-Location services/notification-service
mvn verify
java -jar target/notification-service.jar
```

Use PowerShell 7 for `-MaskInput`. RabbitMQ uses localhost:5672 and user `stadiumrush`.
The database defaults to `./data/notifications` relative to the launch directory.
Keep that directory across restarts or set `NOTIFICATION_DB_URL` to a persistent H2 file URL.

## Getting tickets from the current team services

If Ticket cannot publish Kafka events, the optional HTTP importer can scan tickets instead.
Enable it before starting the worker. It needs Match and Ticket
running, plus realm role `ADMIN` on the service account because Ticket protects its match list.
This role grants broader access than reading tickets. Use a dedicated service account.
Leave import disabled if you already have a RabbitMQ publisher.

```powershell
$env:TICKET_IMPORT_ENABLED = "true"
$env:TICKET_IMPORT_SINCE = [DateTime]::UtcNow.ToString("o")
```

Keep the same UTC start value on subsequent launches to catch tickets issued during downtime.
Every minute the worker scans `GET /matches` at `MATCH_SERVICE_URL` (default http://localhost:8081)
and `GET /tickets/match/{id}` at `TICKET_SERVICE_URL` (default http://localhost:8085).
Only VALID tickets issued on or after that date are imported. A ticket already used or cancelled
before the scan is skipped. This full scan is intended for the project demo.

## RabbitMQ and retries

Start the worker before publishing. Exchange `stadiumrush.events`, routing key `ticket.issued`,
queue `notification.ticket-issued`. Example with a placeholder Keycloak user ID:

```json
{"userId":"replace-with-keycloak-user-id","ticketNumber":"SR-001"}
```

Only trusted publishers should have write access. The worker saves the unique ticket code before
acknowledging the message. Invalid messages and failed inserts go to `notification.ticket-issued.review`.
After correcting the cause, republish those messages to the exchange with the same routing key.

Only enabled users with verified addresses receive mail. Missing recipients, lookup failures
and SMTP failures are retried after 30 seconds, then twice as long up to one hour.
Delivery never updates the ticket. Duplicate messages reuse the existing record.
A crash between SMTP acceptance and saving the sent time can still cause a duplicate email.
