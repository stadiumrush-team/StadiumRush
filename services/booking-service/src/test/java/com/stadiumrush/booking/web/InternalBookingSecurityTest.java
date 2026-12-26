package com.stadiumrush.booking.web;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.util.UUID;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// Sécurité activée, comme avec Keycloak
@SpringBootTest
class InternalBookingSecurityTest {

    @Autowired
    private WebApplicationContext context;

    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
    }

    @Test
    void internalEndpointsNeedTheSharedKey() throws Exception {
        String booking = "/internal/bookings/" + UUID.randomUUID();

        mvc.perform(get(booking)).andExpect(status().isUnauthorized());
        mvc.perform(post(booking + "/confirm")).andExpect(status().isUnauthorized());
        mvc.perform(post(booking + "/confirm").header("X-Internal-Key", "mauvaise-cle"))
                .andExpect(status().isUnauthorized());
        mvc.perform(post(booking + "/confirm").with(jwt().authorities(new SimpleGrantedAuthority("ROLE_CLIENT"))))
                .andExpect(status().isForbidden());
        // Avec la clé, la requête atteint le service : la réservation n'existe pas
        mvc.perform(post(booking + "/confirm").header("X-Internal-Key", "cle-de-test"))
                .andExpect(status().isNotFound());
    }
}
