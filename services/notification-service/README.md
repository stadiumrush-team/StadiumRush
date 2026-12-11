# Notification Service

Start RabbitMQ from the repository root and run the service with Java 21 and Maven:

```powershell
$env:RABBITMQ_PASSWORD = Read-Host "Local RabbitMQ password"
docker compose -f compose.rabbitmq.yaml up -d --wait
mvn -f services/notification-service/pom.xml spring-boot:run
```

RabbitMQ listens on localhost port 5672. Its management page is at http://localhost:15672 with the user `stadiumrush` and the password entered above. Compose sets broker credentials when initializing its data volume.

The service declares the queue and listens for JSON on exchange `stadiumrush.events` with routing key `ticket.issued`. Start the service before publishing so the binding exists.

```json
{"userId":"user-123","ticketNumber":"SR-001"}
```

`RecipientLookup.emailFor` is deliberately left blank. Events go to `notification.ticket-issued.review` until recipient lookup is available. Replay them explicitly once lookup and SMTP are configured. This service does not create users.

Once lookup returns an address, the service can send the confirmation via SMTP. Configure `SMTP_HOST`, `SMTP_PORT`, and `NOTIFICATION_MAIL_FROM` for your environment. No SMTP server starts with this Compose file.
