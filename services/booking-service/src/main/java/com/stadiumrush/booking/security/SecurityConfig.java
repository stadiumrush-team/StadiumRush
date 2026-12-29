package com.stadiumrush.booking.security;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.authorization.AuthorityAuthorizationManager;
import org.springframework.security.authorization.AuthorizationManager;
import org.springframework.security.authorization.AuthorizationManagers;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.intercept.RequestAuthorizationContext;

import java.util.Collection;
import java.util.List;
import java.util.Map;

// Règles d'accès JWT Keycloak (même convention que match-service).
// Désactivable en dev local via booking.security.enabled=false tant que Keycloak n'est pas lancé.
@Configuration
public class SecurityConfig {

    @Bean
    @ConditionalOnProperty(name = "booking.security.enabled", havingValue = "true", matchIfMissing = true)
    SecurityFilterChain securedFilterChain(HttpSecurity http, InternalApiKey internalApiKey) throws Exception {
        http
                .csrf(csrf -> csrf.disable())
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        // Documentation Swagger : ouverte à tout le monde
                        .requestMatchers("/v3/api-docs/**", "/swagger-ui/**", "/swagger-ui.html").permitAll()
                        // Endpoints internes inter-services : clé partagée obligatoire
                        .requestMatchers("/internal/**").access(internalApiKey.required())
                        // Réserver et payer : un client, jamais un administrateur, même s'il a aussi le rôle CLIENT
                        .requestMatchers(HttpMethod.POST, "/bookings", "/bookings/*/pay").access(clientOnly())
                        // Toutes les réservations et les ventes : seulement ADMIN
                        .requestMatchers("/bookings/admin/**").hasRole("ADMIN")
                        // Consulter ou annuler : le client pour les siennes, ou un administrateur
                        .requestMatchers("/bookings/**").hasAnyRole("CLIENT", "ADMIN")
                        .anyRequest().authenticated())
                .oauth2ResourceServer(oauth -> oauth
                        .jwt(jwt -> jwt.jwtAuthenticationConverter(jwtAuthenticationConverter())));
        return http.build();
    }

    @Bean
    @ConditionalOnProperty(name = "booking.security.enabled", havingValue = "false")
    SecurityFilterChain openDevFilterChain(HttpSecurity http) throws Exception {
        http
                .csrf(csrf -> csrf.disable())
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth.anyRequest().permitAll());
        return http.build();
    }

    private static AuthorizationManager<RequestAuthorizationContext> clientOnly() {
        return AuthorizationManagers.allOf(
                AuthorityAuthorizationManager.hasRole("CLIENT"),
                AuthorizationManagers.not(AuthorityAuthorizationManager.hasRole("ADMIN")));
    }

    private JwtAuthenticationConverter jwtAuthenticationConverter() {
        JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(this::extractRealmRoles);
        return converter;
    }

    private Collection<GrantedAuthority> extractRealmRoles(Jwt jwt) {
        Map<String, Object> realmAccess = jwt.getClaimAsMap("realm_access");
        if (realmAccess == null) {
            return List.of();
        }
        Object roles = realmAccess.get("roles");
        if (!(roles instanceof Collection<?> list)) {
            return List.of();
        }
        return list.stream()
                .map(role -> (GrantedAuthority) new SimpleGrantedAuthority("ROLE_" + role))
                .toList();
    }
}
