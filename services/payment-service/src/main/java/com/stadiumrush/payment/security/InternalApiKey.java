package com.stadiumrush.payment.security;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.security.authorization.AuthorizationManager;
import org.springframework.security.web.access.intercept.RequestAuthorizationContext;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

// Clé partagée entre les services : elle protège les endpoints internes, joignables directement sur le port du service
@Component
public class InternalApiKey {

    public static final String HEADER = "X-Internal-Key";

    private final byte[] expected;

    public InternalApiKey(@Value("${internal.api-key}") String key) {
        if (key.isBlank()) {
            throw new IllegalStateException("internal.api-key ne doit pas être vide");
        }
        this.expected = key.getBytes(StandardCharsets.UTF_8);
    }

    // Règle d'accès à utiliser dans SecurityConfig
    public AuthorizationManager<RequestAuthorizationContext> required() {
        return (authentication, context) -> new AuthorizationDecision(matches(context.getRequest()));
    }

    private boolean matches(HttpServletRequest request) {
        String received = request.getHeader(HEADER);
        return received != null && MessageDigest.isEqual(expected, received.getBytes(StandardCharsets.UTF_8));
    }
}
