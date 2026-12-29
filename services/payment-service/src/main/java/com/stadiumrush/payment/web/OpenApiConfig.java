package com.stadiumrush.payment.web;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeType;
import io.swagger.v3.oas.annotations.info.Info;
import io.swagger.v3.oas.annotations.security.OAuthFlow;
import io.swagger.v3.oas.annotations.security.OAuthFlows;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.security.SecurityScheme;
import io.swagger.v3.oas.annotations.servers.Server;
import org.springframework.context.annotation.Configuration;

// Documentation Swagger. Le bouton « Authorize » demande un jeton à Keycloak avec un compte de test.
// Serveur "/" : « Try it out » appelle l'adresse où la page est ouverte, la Gateway ou le service.
@Configuration
@OpenAPIDefinition(
        info = @Info(title = "Payment Service", version = "1.0", description = "Suivi des paiements simulés, des remboursements et du scénario de test."),
        servers = @Server(url = "/"),
        security = @SecurityRequirement(name = "keycloak"))
@SecurityScheme(
        name = "keycloak",
        type = SecuritySchemeType.OAUTH2,
        flows = @OAuthFlows(password = @OAuthFlow(
                tokenUrl = "${spring.security.oauth2.resourceserver.jwt.issuer-uri:}/protocol/openid-connect/token")))
public class OpenApiConfig {
}
