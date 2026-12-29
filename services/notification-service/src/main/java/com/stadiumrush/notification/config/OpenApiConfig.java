package com.stadiumrush.notification.config;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeType;
import io.swagger.v3.oas.annotations.info.Info;
import io.swagger.v3.oas.annotations.security.OAuthFlow;
import io.swagger.v3.oas.annotations.security.OAuthFlows;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.security.SecurityScheme;
import io.swagger.v3.oas.annotations.servers.Server;
import org.springframework.context.annotation.Configuration;

// Swagger documentation. The "Authorize" button asks Keycloak for a token with a test account.
// Server "/": "Try it out" calls the address the page was opened from, the Gateway or this service.
@Configuration
@OpenAPIDefinition(
        info = @Info(title = "Notification Service", version = "1.0", description = "Suivi et relance des e-mails de billet."),
        servers = @Server(url = "/"),
        security = @SecurityRequirement(name = "keycloak"))
@SecurityScheme(
        name = "keycloak",
        type = SecuritySchemeType.OAUTH2,
        flows = @OAuthFlows(password = @OAuthFlow(
                tokenUrl = "${spring.security.oauth2.resourceserver.jwt.issuer-uri:}/protocol/openid-connect/token")))
public class OpenApiConfig {
}
