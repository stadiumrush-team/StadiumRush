package com.stadiumrush.common.security;

import org.springframework.security.oauth2.jwt.Jwt;

/** The authenticated user, read from the Keycloak JWT. clientId is the JWT subject. */
public record CurrentUser(String id, String email, boolean admin) {

    public static CurrentUser from(Jwt jwt) {
        boolean admin = SecurityConfig.realmRoles(jwt).stream()
                .anyMatch(a -> "ROLE_ADMIN".equals(a.getAuthority()));
        return new CurrentUser(jwt.getSubject(), jwt.getClaimAsString("email"), admin);
    }
}
