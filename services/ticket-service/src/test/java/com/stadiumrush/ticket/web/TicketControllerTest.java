package com.stadiumrush.ticket.web;

import com.stadiumrush.ticket.domain.TicketService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
class TicketControllerTest {

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private TicketService service;

    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).build();
    }

    @Test
    void issueListAndValidateTicketFlow() throws Exception {
        UUID reservationId = UUID.randomUUID();
        String body = """
                {
                  "reservationId": "%s",
                  "matchId": 1,
                  "seatId": 101,
                  "sectionCode": "A",
                  "seatLabel": "A12",
                  "homeTeam": "Paris SG",
                  "awayTeam": "Marseille",
                  "stadiumName": "Parc des Princes",
                  "price": 35.00,
                  "currency": "EUR"
                }
                """.formatted(reservationId);

        mvc.perform(post("/tickets")
                        .header("X-User-Id", "client-http")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.reservationId").value(reservationId.toString()))
                .andExpect(jsonPath("$.seatLabel").value("A12"))
                .andExpect(jsonPath("$.status").value("VALID"));

        mvc.perform(get("/tickets/me").header("X-User-Id", "client-http"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].reservationId").value(reservationId.toString()));

        String qr = service.getByReservationAuthorized(reservationId, "client-http", false).getQrCode();

        mvc.perform(post("/tickets/validate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\": \"" + qr + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("USED"));

        mvc.perform(post("/tickets/validate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\": \"" + qr + "\"}"))
                .andExpect(status().isConflict());
    }
}
