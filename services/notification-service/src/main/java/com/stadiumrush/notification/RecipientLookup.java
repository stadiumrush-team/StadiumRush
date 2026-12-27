package com.stadiumrush.notification;

import java.time.Duration;
import java.util.Optional;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.web.client.RestClient;

@Component
public class RecipientLookup {
    private final RestClient client;
    private final String realm;
    private final String clientId;
    private final String secret;

    RecipientLookup(@Value("${notification.keycloak-url}") String url,
                    @Value("${notification.realm}") String realm,
                    @Value("${notification.client-id}") String clientId,
                    @Value("${notification.client-secret}") String secret) {
        this.client = http(url);
        this.realm = realm;
        this.clientId = clientId;
        this.secret = secret;
    }

    static RestClient http(String url) {
        var factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(3));
        factory.setReadTimeout(Duration.ofSeconds(5));
        return RestClient.builder().baseUrl(url).requestFactory(factory).build();
    }

    String token() {
        var form = new LinkedMultiValueMap<String, String>();
        form.add("grant_type", "client_credentials");
        form.add("client_id", clientId);
        form.add("client_secret", secret);
        var response = client.post().uri("/realms/{realm}/protocol/openid-connect/token", realm)
                .contentType(MediaType.APPLICATION_FORM_URLENCODED).body(form)
                .retrieve().body(Token.class);
        if (response == null || response.access_token() == null || response.access_token().isBlank()) {
            throw new IllegalStateException("Missing Keycloak access token");
        }
        return response.access_token();
    }

    public Optional<String> emailFor(String userId) {
        String token = token();
        var user = client.get().uri("/admin/realms/{realm}/users/{id}", realm, userId)
                .headers(h -> h.setBearerAuth(token)).retrieve().body(User.class);
        return Optional.ofNullable(user)
                .filter(u -> userId.equals(u.id()) && u.enabled() && u.emailVerified())
                .map(User::email).filter(email -> !email.isBlank());
    }

    record Token(String access_token) {}
    record User(String id, String email, boolean enabled, boolean emailVerified) {}
}
