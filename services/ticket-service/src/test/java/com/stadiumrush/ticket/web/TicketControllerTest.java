package com.stadiumrush.ticket.web;

import com.stadiumrush.ticket.client.BookingServiceClient;
import com.stadiumrush.ticket.client.BookingServiceClient.BookingResponse;
import com.stadiumrush.ticket.domain.TicketService;
import feign.FeignException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.math.BigDecimal;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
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

    @MockitoBean
    private BookingServiceClient bookingClient;

    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).build();
    }

    @Test
    void issueListAndValidateTicketFlow() throws Exception {
        UUID reservationId = UUID.randomUUID();
        when(bookingClient.getBooking(reservationId)).thenReturn(booking(reservationId, "client-http", "CONFIRMED"));

        mvc.perform(post("/tickets")
                        .header("X-User-Id", "client-http")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(issueBody(reservationId)))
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

    // F07 : pas de billet sans vente confirmée, ni pour la réservation d'un autre
    @Test
    void ticketNeedsAConfirmedBookingOfTheRequester() throws Exception {
        UUID unknown = UUID.randomUUID();
        UUID unpaid = UUID.randomUUID();
        UUID someoneElse = UUID.randomUUID();
        when(bookingClient.getBooking(unknown)).thenThrow(mock(FeignException.NotFound.class));
        when(bookingClient.getBooking(unpaid)).thenReturn(booking(unpaid, "client-http", "PENDING_PAYMENT"));
        when(bookingClient.getBooking(someoneElse)).thenReturn(booking(someoneElse, "autre", "CONFIRMED"));

        issue(unknown).andExpect(status().isNotFound());
        issue(unpaid).andExpect(status().isConflict());
        issue(someoneElse).andExpect(status().isForbidden());

        assertFalse(service.existsForReservation(unpaid));
        assertFalse(service.existsForReservation(someoneElse));
    }

    // Le contenu du billet vient de booking-service, pas de la requête
    @Test
    void ticketIgnoresDetailsSentByTheClient() throws Exception {
        UUID reservationId = UUID.randomUUID();
        when(bookingClient.getBooking(reservationId)).thenReturn(booking(reservationId, "client-http", "CONFIRMED"));

        mvc.perform(post("/tickets")
                        .header("X-User-Id", "client-http")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"reservationId":"%s","seatLabel":"VIP 1","price":0}
                                """.formatted(reservationId)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.seatLabel").value("A12"))
                .andExpect(jsonPath("$.price").value(35.00));
    }

    @Test
    void bookingServiceDownAnswers503() throws Exception {
        UUID reservationId = UUID.randomUUID();
        when(bookingClient.getBooking(reservationId)).thenThrow(mock(FeignException.class));

        issue(reservationId).andExpect(status().isServiceUnavailable());
    }

    private ResultActions issue(UUID reservationId) throws Exception {
        return mvc.perform(post("/tickets")
                .header("X-User-Id", "client-http")
                .contentType(MediaType.APPLICATION_JSON)
                .content(issueBody(reservationId)));
    }

    private static String issueBody(UUID reservationId) {
        return "{\"reservationId\":\"" + reservationId + "\"}";
    }

    private static BookingResponse booking(UUID id, String customerId, String status) {
        return new BookingResponse(id, 1L, 101L, "A12", "A", customerId, new BigDecimal("35.00"), "EUR", status);
    }
}
