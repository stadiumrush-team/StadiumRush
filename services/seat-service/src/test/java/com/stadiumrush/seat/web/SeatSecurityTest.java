package com.stadiumrush.seat.web;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// Sécurité activée, comme avec Keycloak
@SpringBootTest
class SeatSecurityTest {

    @Autowired
    private WebApplicationContext context;

    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
    }

    private static final String SECTIONS = """
            {"sections":[{"code":"A","rowCount":1,"seatsPerRow":2}]}""";

    // La documentation se lit sans jeton et ne montre pas les adresses internes
    @Test
    void swaggerIsPublic() throws Exception {
        mvc.perform(get("/swagger-ui/index.html")).andExpect(status().isOk());
        mvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.info.title").value("Seat Service"))
                .andExpect(jsonPath("$.paths['/seats/matches/{matchId}']").exists())
                .andExpect(jsonPath("$.paths['/internal/seats/{seatId}']").doesNotExist());
    }

    @Test
    void onlyAdminPreparesSeatsAndSeesOccupancy() throws Exception {
        mvc.perform(prepare(1)).andExpect(status().isUnauthorized());
        mvc.perform(prepare(1).with(jwt().authorities(new SimpleGrantedAuthority("ROLE_CLIENT"))))
                .andExpect(status().isForbidden());
        mvc.perform(prepare(1).with(jwt().authorities(new SimpleGrantedAuthority("ROLE_ADMIN"))))
                .andExpect(status().isCreated());

        mvc.perform(get("/seats/matches/1/occupancy")).andExpect(status().isUnauthorized());
        mvc.perform(get("/seats/matches/1/occupancy")
                .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_ADMIN")))).andExpect(status().isOk());
    }

    @Test
    void seatPlanStaysPublic() throws Exception {
        mvc.perform(prepare(2).with(jwt().authorities(new SimpleGrantedAuthority("ROLE_ADMIN"))));

        mvc.perform(get("/seats/matches/2")).andExpect(status().isOk());
    }

    @Test
    void internalEndpointsNeedTheSharedKey() throws Exception {
        mvc.perform(get("/internal/seats/999")).andExpect(status().isUnauthorized());
        mvc.perform(get("/internal/seats/999").header("X-Internal-Key", "mauvaise-cle"))
                .andExpect(status().isUnauthorized());
        // Même un administrateur ne passe pas sans la clé
        mvc.perform(get("/internal/seats/999").with(jwt().authorities(new SimpleGrantedAuthority("ROLE_ADMIN"))))
                .andExpect(status().isForbidden());
        // Avec la clé, la requête atteint le service : la place n'existe pas
        mvc.perform(get("/internal/seats/999").header("X-Internal-Key", "cle-de-test"))
                .andExpect(status().isNotFound());
    }

    private static MockHttpServletRequestBuilder prepare(int matchId) {
        return post("/seats/matches/" + matchId + "/prepare")
                .contentType(MediaType.APPLICATION_JSON)
                .content(SECTIONS);
    }
}
