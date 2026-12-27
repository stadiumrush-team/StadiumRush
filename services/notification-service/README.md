# Notification Service

Java 21, Maven, RabbitMQ, Keycloak and SMTP. Run one instance with its own persistent H2 data directory.
This worker has no public HTTP endpoint. Build it separately from the root Maven project.

## Local setup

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

Ticket publishes Kafka events only. This worker uses RabbitMQ only. To connect them without
editing Ticket, enable the HTTP importer before starting the worker. It needs Match and Ticket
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
