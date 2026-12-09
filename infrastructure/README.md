# StadiumRush infrastructure

Copy `.env.example` to `.env`, then run `docker compose up --build` from the repository root.

| Service | Local port | Check |
|---|---:|---|
| Config Server | 8888 | [Gateway configuration](http://localhost:8888/api-gateway/default) |
| Eureka Discovery | 8761 | [Eureka dashboard](http://localhost:8761/) |
| API Gateway | 8080 | [Gateway health](http://localhost:8080/actuator/health) |

Discovery and Gateway read their ports from Config Server. Their Maven POMs declare the Config Client dependency. Their local application YAML tells the client where to connect. Config Server starts on its own port first, so it can serve the other applications without a startup loop. It registers in Eureka once Eureka becomes available.

Docker Compose uses the service names as network hostnames. For example, Gateway can reach Config Server at `http://config-service:8888`. Image names use the same names for clarity. The Compose port mappings expose the published ports on localhost only.

Config Server uses the YAML files bundled under its `config-repo` resource directory. Update those files and rebuild the Config Server image to apply changes. The files contain shared development settings.

Eureka lists services that actually register. Config Server, Gateway and the six business services register once running. Gateway routes the public paths of each business service through Eureka (`lb://`); see `config-repo/api-gateway.yml`. It checks the Keycloak JWT before routing.

For a build without Docker, run `mvn -B -ntp verify` from the root. Start the packaged JARs in this order in separate terminals: Config Server, Discovery, the business services, Gateway. Defaults use localhost. The root README lists the business services, the Keycloak accounts and a walkthrough.
