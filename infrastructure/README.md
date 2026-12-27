# StadiumRush infrastructure

Run `docker compose up --build` from the repository root.

| Service | Local port | Check |
|---|---:|---|
| Config Server | 8888 | [Gateway configuration](http://localhost:8888/api-gateway/default) |
| Eureka Discovery | 8761 | [Eureka dashboard](http://localhost:8761/) |
| API Gateway | 8080 | [Gateway health](http://localhost:8080/actuator/health) |

Discovery and Gateway read their ports from Config Server. Their Maven POMs declare the Config Client dependency. Their local application YAML tells the client where to connect. Config Server starts on its own port first, so it can serve the other applications without a startup loop. It registers in Eureka once Eureka becomes available.

Docker Compose uses the service names as network hostnames. For example, Gateway can reach Config Server at `http://config-service:8888`. Image names use the same names for clarity. The Compose port mappings expose the published ports on localhost only.

Config Server uses the YAML files bundled under its `config-repo` resource directory. Update those files and rebuild the Config Server image to apply changes. The files contain shared development settings.

Eureka lists services that actually register. Config Server and Gateway register once running. Gateway has no business routes yet.

For a build without Docker, run `mvn -B -ntp verify` from the root. Start the packaged JARs in this order in separate terminals: Config Server, Discovery, Gateway. Defaults use localhost.

Internal endpoints (`/internal/**` on Booking and Seat, `POST /payments/charge`) require a shared key in the `X-Internal-Key` header. Set the same `INTERNAL_API_KEY` for `booking-service`, `seat-service`, `payment-service` and `ticket-service`. The default value is for local development only.

Seat Service checks Keycloak tokens like the other services: preparing seats and viewing occupancy need the `ADMIN` role, and the seat plan stays public. Without Keycloak, set `SEAT_SECURITY_ENABLED=false`.
