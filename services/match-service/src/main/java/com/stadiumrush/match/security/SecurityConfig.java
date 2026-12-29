package com.stadiumrush.match.security;

import java.util.Collection;
import java.util.List;
import java.util.Map;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.web.SecurityFilterChain;

// Classe de configuration : les règles du gardien
@Configuration
public class SecurityConfig {

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
                // API sans formulaire ni cookie : on désactive CSRF
                .csrf(csrf -> csrf.disable())
                // Pas de session : chaque requête apporte son propre jeton
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                // Les règles d'accès (l'ordre est important)
                .authorizeHttpRequests(auth -> auth
                        // Documentation Swagger : ouverte à tout le monde
                        .requestMatchers("/v3/api-docs/**", "/swagger-ui/**", "/swagger-ui.html").permitAll()
                        // Rapports de ventes : seulement ADMIN, même en lecture
                        .requestMatchers(HttpMethod.GET, "/matches/*/sales-reports").hasRole("ADMIN")
                        // Matchs en brouillon, tarifs à compléter et stades : seulement ADMIN
                        .requestMatchers("/matches/admin/**", "/stadiums/**").hasRole("ADMIN")
                        // Lire les matchs : ouvert à tout le monde
                        .requestMatchers(HttpMethod.GET, "/matches/**").permitAll()
                        // Créer, modifier, lancer le Job : seulement ADMIN
                        .requestMatchers("/matches/**").hasRole("ADMIN")
                        // Tout le reste : il faut un jeton valide
                        .anyRequest().authenticated())
                // Le service vérifie les jetons JWT de Keycloak
                .oauth2ResourceServer(oauth -> oauth
                        .jwt(jwt -> jwt.jwtAuthenticationConverter(jwtAuthenticationConverter())));
        return http.build();
    }

    // Explique à Spring où trouver les rôles dans le jeton
    private JwtAuthenticationConverter jwtAuthenticationConverter() {
        JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(this::extractRealmRoles);
        return converter;
    }

    // Lit "realm_access.roles" et transforme ADMIN en ROLE_ADMIN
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