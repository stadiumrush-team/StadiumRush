package com.stadiumrush.booking.web;

import com.stadiumrush.booking.domain.Booking;
import com.stadiumrush.booking.domain.BookingRepository;
import com.stadiumrush.booking.domain.BookingStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.UUID;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// Ce que l'administrateur peut faire, et ce qu'il ne peut plus faire : réserver
@SpringBootTest
class AdminBookingTest {

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private BookingRepository repository;

    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        repository.deleteAll();
    }

    @Test
    void adminCannotBookOrPay() throws Exception {
        String pay = "/bookings/" + UUID.randomUUID() + "/pay";

        mvc.perform(createBooking(roles("ADMIN"))).andExpect(status().isForbidden());
        mvc.perform(createBooking(roles("CLIENT", "ADMIN"))).andExpect(status().isForbidden());
        mvc.perform(post(pay).with(roles("ADMIN"))).andExpect(status().isForbidden());
        // Un client passe : la requête atteint le service, qui ne connaît pas cette réservation
        mvc.perform(post(pay).with(roles("CLIENT"))).andExpect(status().isNotFound());
    }

    @Test
    void onlyAdminSeesAllBookings() throws Exception {
        mvc.perform(get("/bookings/admin")).andExpect(status().isUnauthorized());
        mvc.perform(get("/bookings/admin").with(roles("CLIENT"))).andExpect(status().isForbidden());
        mvc.perform(get("/bookings/admin/sales").with(roles("CLIENT"))).andExpect(status().isForbidden());
        mvc.perform(get("/bookings/admin").with(roles("ADMIN"))).andExpect(status().isOk());
    }

    @Test
    void filtersByMatchAndStatus() throws Exception {
        save(1L, BookingStatus.CONFIRMED, "150.00");
        save(1L, BookingStatus.EXPIRED, "150.00");
        save(2L, BookingStatus.CONFIRMED, "80.00");

        mvc.perform(get("/bookings/admin").with(roles("ADMIN")))
                .andExpect(jsonPath("$.total").value(3));
        mvc.perform(get("/bookings/admin").param("matchId", "1").param("status", "CONFIRMED").with(roles("ADMIN")))
                .andExpect(jsonPath("$.total").value(1))
                .andExpect(jsonPath("$.items[0].matchId").value(1))
                .andExpect(jsonPath("$.items[0].status").value("CONFIRMED"));
        mvc.perform(get("/bookings/admin").param("size", "2").param("page", "1").with(roles("ADMIN")))
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.pages").value(2));
    }

    @Test
    void revenueOnlyCountsConfirmedBookings() throws Exception {
        save(1L, BookingStatus.CONFIRMED, "150.00");
        save(1L, BookingStatus.CONFIRMED, "80.00");
        save(1L, BookingStatus.PENDING_PAYMENT, "150.00");
        save(1L, BookingStatus.PAYMENT_FAILED, "150.00");

        mvc.perform(get("/bookings/admin/sales").with(roles("ADMIN")))
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].revenue").value(230.0))
                .andExpect(jsonPath("$[0].counts.CONFIRMED").value(2))
                .andExpect(jsonPath("$[0].counts.PENDING_PAYMENT").value(1))
                .andExpect(jsonPath("$[0].counts.PAYMENT_FAILED").value(1));
    }

    private static MockHttpServletRequestBuilder createBooking(
            RequestPostProcessor user) {
        return post("/bookings").with(user)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"matchId\": 1, \"seatId\": 1}");
    }

    private static RequestPostProcessor roles(String... names) {
        return jwt().authorities(Arrays.stream(names)
                .map(name -> (GrantedAuthority) new SimpleGrantedAuthority("ROLE_" + name))
                .toList());
    }

    private void save(Long matchId, BookingStatus status, String amount) {
        Booking booking = new Booking();
        booking.setId(UUID.randomUUID());
        booking.setMatchId(matchId);
        booking.setSeatId(10L);
        booking.setCustomerId("client-1");
        booking.setAmount(new BigDecimal(amount));
        booking.setCurrency("MAD");
        booking.setStatus(status);
        repository.saveAndFlush(booking);
    }
}
