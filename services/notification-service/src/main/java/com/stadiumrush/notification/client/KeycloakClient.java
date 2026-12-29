package com.stadiumrush.notification.client;

import com.stadiumrush.notification.dto.KeycloakUser;
import com.stadiumrush.notification.dto.TokenResponse;
import java.util.Optional;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.web.client.RestClient;

@Component
public class KeycloakClient {
    private final RestClient client;
    private final String realm;
    private final String clientId;
    private final String secret;

    public KeycloakClient(@Value("${notification.keycloak-url}") String url,
                    @Value("${notification.realm}") String realm,
                    @Value("${notification.client-id}") String clientId,
                    @Value("${notification.client-secret}") String secret) {
        this.client = HttpClients.create(url);
        this.realm = realm;
        this.clientId = clientId;
        this.secret = secret;
    }

    public String token() {
        var form = new LinkedMultiValueMap<String, String>();
        form.add("grant_type", "client_credentials");
        form.add("client_id", clientId);
        form.add("client_secret", secret);
        var response = client.post().uri("/realms/{realm}/protocol/openid-connect/token", realm)
                .contentType(MediaType.APPLICATION_FORM_URLENCODED).body(form)
                .retrieve().body(TokenResponse.class);
        if (response == null || response.accessToken() == null || response.accessToken().isBlank()) {
            throw new IllegalStateException("Missing Keycloak access token");
        }
        return response.accessToken();
    }

    public Optional<String> emailFor(String userId) {
        String token = token();
        var user = client.get().uri("/admin/realms/{realm}/users/{id}", realm, userId)
                .headers(h -> h.setBearerAuth(token)).retrieve().body(KeycloakUser.class);
        return Optional.ofNullable(user)
                .filter(u -> userId.equals(u.id()) && u.enabled() && u.emailVerified())
                .map(KeycloakUser::email).filter(email -> !email.isBlank());
    }
}
