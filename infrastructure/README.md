# StadiumRush infrastructure

Run `docker compose up --build` from the repository root.

| Service | Local port | Check |
|---|---:|---|
| Config Server | 8888 | [Gateway configuration](http://localhost:8888/api-gateway/default) |
| Eureka Discovery | 8761 | [Eureka dashboard](http://localhost:8761/) |
| API Gateway | 8080 | [Gateway health](http://localhost:8080/actuator/health) |
| Keycloak | 8180 | [stadiumrush realm](http://localhost:8180/realms/stadiumrush) |
| Mail (MailHog) | 8025 | [Test inbox](http://localhost:8025) |

Discovery and Gateway read their ports from Config Server. Their Maven POMs declare the Config Client dependency. Their local application YAML tells the client where to connect. Config Server starts on its own port first, so it can serve the other applications without a startup loop. It registers in Eureka once Eureka becomes available.

Docker Compose uses the service names as network hostnames. For example, Gateway can reach Config Server at `http://config-service:8888`. Image names use the same names for clarity. The Compose port mappings expose the published ports on localhost only.

Config Server uses the YAML files bundled under its `config-repo` resource directory. Update those files and rebuild the Config Server image to apply changes. The files contain shared development settings.

Eureka lists services that actually register. Config Server and Gateway register once running.

For a build without Docker, run `mvn -B -ntp verify` from the root. Start the packaged JARs in this order in separate terminals: Config Server, Discovery, Gateway. Defaults use localhost.

Internal endpoints (`/internal/**` on Booking and Seat, `POST /payments/charge`) require a shared key in the `X-Internal-Key` header. Set the same `INTERNAL_API_KEY` for `match-service`, `booking-service`, `seat-service`, `payment-service` and `ticket-service`. The default value is for local development only.

Seat Service checks Keycloak tokens like the other services: preparing seats and viewing occupancy need the `ADMIN` role, and the seat plan stays public. Without Keycloak, set `SEAT_SECURITY_ENABLED=false`.

## Sign-in

`docker compose up keycloak` starts Keycloak with the `stadiumrush` realm and the StadiumRush login theme (`keycloak/themes/stadiumrush`). The frontend at `http://localhost:4200` redirects to it to sign in and to create an account (authorization code flow with PKCE), then sends the access token to the Gateway. New accounts get the `CLIENT` role. They confirm their e-mail address with a link, then choose their password. Read these messages in the test inbox at http://localhost:8025: nothing is sent to a real address. Set `SMTP_HOST` and `SMTP_PORT` on Keycloak to use another mail server.

| Test account | Password | Role | Can do |
|---|---|---|---|
| `client.test` | `client123` | `CLIENT` | Choose a seat, book, pay, follow own bookings, print tickets |
| `admin.test` | `admin123` | `ADMIN` | Manage stadiums, matches, sales and users, follow bookings, payments, e-mails and reports, check tickets at the entrance. Cannot book |

These accounts and the default admin password are for local development only.

Keycloak imports the realm only if it does not exist yet. After a change to `stadiumrush-realm.json`, recreate the container: `docker compose up --force-recreate keycloak`. If you run your own Keycloak, delete the `stadiumrush` realm, import the file again, and copy the theme into its `themes` directory. This removes the accounts created in that realm.

The Keycloak address used by the frontend is in `frontend/src/app/auth/auth.config.ts`. When Keycloak does not answer, the match list and seat plans stay visible, and signing in shows an error message.

The user management screen calls the Keycloak Admin API through the Gateway (`/users/**`), with the token of the signed-in administrator. The `ADMIN` role contains the Keycloak permissions `view-users` and `manage-users`, so no Keycloak password is stored in the frontend or the Gateway. Set `KEYCLOAK_URL` on the Gateway if Keycloak is not on `http://localhost:8180`.

## API documentation

Every service documents its API with Swagger. The Gateway gathers the six documents on one page. Pick a service in the list at the top right.

| Started with | Swagger page |
|---|---|
| `compose.local.yaml` | http://localhost:18080/swagger-ui.html |
| `compose.yaml` or `java -jar` | http://localhost:8080/swagger-ui.html |
| One service alone | http://localhost:8081/swagger-ui.html to 8086 |

To try a protected request, click **Authorize**, enter a test account in `username` and `password`, and leave the other fields as they are. The token lasts 5 minutes. After that, requests answer 401: click **Authorize**, then **Logout**, and sign in again.

Internal endpoints (`/internal/**` and `POST /payments/charge`) are left out, since the Gateway does not route them. The pages need no token. Set `SWAGGER_ENABLED=false` on the Gateway and the services to turn them off.

If your Keycloak was created before this page existed, **Authorize** fails with a network error. `compose.local.yaml` fixes this by itself at the next start. Otherwise recreate Keycloak as described above.

## Postman

`postman/StadiumRush.postman_collection.json` plays a complete purchase through the Gateway: an administrator opens a match, a client books and pays, the ticket and its e-mail arrive, then the ticket is checked at the entrance. It also covers a refused card, a slow bank and forbidden requests.

1. Start the application with `docker compose -f compose.local.yaml up -d`.
2. In Postman, choose **Import** and select the file.
3. Open the **StadiumRush** collection and click **Run**. The requests can also be sent one by one, from top to bottom.

The addresses and test accounts are in the **Variables** tab of the collection. Set `baseUrl` to `http://localhost:8080` with `compose.yaml`. Each run adds one stadium and one match, and closes its sales at the end. The slow bank request takes 5 seconds.

Without Postman: `npx newman run postman/StadiumRush.postman_collection.json`.
