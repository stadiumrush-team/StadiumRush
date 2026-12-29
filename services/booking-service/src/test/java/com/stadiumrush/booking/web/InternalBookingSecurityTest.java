package com.stadiumrush.booking.web;

import com.stadiumrush.booking.domain.Booking;
import com.stadiumrush.booking.domain.BookingRepository;
import com.stadiumrush.booking.domain.BookingStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.math.BigDecimal;
import java.util.UUID;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// Sécurité activée, comme avec Keycloak
@SpringBootTest
class InternalBookingSecurityTest {

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private BookingRepository repository;

    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
    }

    // La documentation se lit sans jeton et ne montre pas les adresses internes
    @Test
    void swaggerIsPublic() throws Exception {
        mvc.perform(get("/swagger-ui/index.html")).andExpect(status().isOk());
        mvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.info.title").value("Booking Service"))
                .andExpect(jsonPath("$.paths['/bookings/{id}/pay']").exists())
                .andExpect(jsonPath("$.paths['/internal/bookings/{id}']").doesNotExist());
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

    @Test
    void listsOnlyTheBookingsOfTheMatch() throws Exception {
        Booking wanted = repository.saveAndFlush(booking(701L));
        repository.saveAndFlush(booking(702L));

        mvc.perform(get("/internal/bookings").param("matchId", "701")).andExpect(status().isUnauthorized());
        mvc.perform(get("/internal/bookings").param("matchId", "701").header("X-Internal-Key", "cle-de-test"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(wanted.getId().toString()))
                .andExpect(jsonPath("$[0].status").value("CONFIRMED"));
    }

    private static Booking booking(Long matchId) {
        Booking booking = new Booking();
        booking.setId(UUID.randomUUID());
        booking.setMatchId(matchId);
        booking.setSeatId(10L);
        booking.setCustomerId("client-1");
        booking.setAmount(new BigDecimal("150.00"));
        booking.setCurrency("MAD");
        booking.setStatus(BookingStatus.CONFIRMED);
        return booking;
    }
}
