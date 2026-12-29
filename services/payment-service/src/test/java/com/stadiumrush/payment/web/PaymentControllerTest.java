package com.stadiumrush.payment.web;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.JwtRequestPostProcessor;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.util.UUID;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// Sécurité activée, comme avec Keycloak
@SpringBootTest
class PaymentControllerTest {

    @Autowired
    private WebApplicationContext context;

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
                .andExpect(jsonPath("$.info.title").value("Payment Service"))
                .andExpect(jsonPath("$.paths['/payments/{id}']").exists())
                .andExpect(jsonPath("$.paths['/payments/charge']").doesNotExist());
    }

    // booking-service lit status, reference et message, et compte les 5xx comme des pannes
    @Test
    void chargeAnswersTheContractExpectedByBookingService() throws Exception {
        charge(UUID.randomUUID(), "35.00", "SUCCESS")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SUCCEEDED"))
                .andExpect(jsonPath("$.reference").isNotEmpty());
        charge(UUID.randomUUID(), "35.00", "REFUSED")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("REFUSED"))
                .andExpect(jsonPath("$.message").isNotEmpty());
        charge(UUID.randomUUID(), "35.00", "FAILURE")
                .andExpect(status().isServiceUnavailable());
    }

    @Test
    void invalidChargeIsRejected() throws Exception {
        charge(UUID.randomUUID(), "-5.00", "SUCCESS").andExpect(status().isBadRequest());
        charge(UUID.randomUUID(), "35.00", "INCONNU").andExpect(status().isBadRequest());
    }

    @Test
    void chargeNeedsTheSharedKey() throws Exception {
        String body = """
                {"reservationId":"%s","customerId":"client-http","amount":0.01,"currency":"EUR"}
                """.formatted(UUID.randomUUID());

        mvc.perform(post("/payments/charge").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isUnauthorized());
        mvc.perform(post("/payments/charge").header("X-Internal-Key", "mauvaise-cle")
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isUnauthorized());
        mvc.perform(post("/payments/charge").with(user("client-http", "CLIENT"))
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isForbidden());
    }

    @Test
    void customerSeesOnlyOwnPayments() throws Exception {
        UUID reservationId = UUID.randomUUID();
        charge(reservationId, "35.00", "SUCCESS");
        String url = "/payments/reservation/" + reservationId;

        mvc.perform(get(url)).andExpect(status().isUnauthorized());
        mvc.perform(get(url).with(user("client-http", "CLIENT")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.amount").value(35.00));
        mvc.perform(get(url).with(user("autre", "CLIENT")).header("X-User-Id", "client-http"))
                .andExpect(status().isForbidden());
        mvc.perform(get("/payments/me").with(user("autre", "CLIENT")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isEmpty());
    }

    @Test
    void adminViewsAttemptsAndChoosesDefaultScenario() throws Exception {
        mvc.perform(get("/payments/admin").with(user("client-http", "CLIENT"))).andExpect(status().isForbidden());

        changeScenario("REFUSAL").andExpect(jsonPath("$.scenario").value("REFUSED"));
        try {
            charge(UUID.randomUUID(), "35.00", "").andExpect(jsonPath("$.status").value("REFUSED"));
        } finally {
            changeScenario("SUCCESS");
        }

        mvc.perform(get("/payments/admin").param("status", "REFUSED").with(user("admin", "ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].payment.status").value("REFUSED"))
                .andExpect(jsonPath("$[0].attempts[0].result").value("REFUSED"));
        mvc.perform(get("/payments/admin/refunds").with(user("admin", "ADMIN"))).andExpect(status().isOk());
    }

    private ResultActions charge(UUID reservationId, String amount, String scenario) throws Exception {
        return mvc.perform(post("/payments/charge")
                .header("X-Internal-Key", "cle-de-test")
                .header("Idempotency-Key", reservationId.toString())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"reservationId":"%s","matchId":1,"seatId":10,"customerId":"client-http",
                         "amount":%s,"currency":"EUR","scenario":"%s"}
                        """.formatted(reservationId, amount, scenario)));
    }

    private ResultActions changeScenario(String scenario) throws Exception {
        return mvc.perform(put("/payments/admin/scenario").with(user("admin", "ADMIN"))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"scenario\":\"%s\"}".formatted(scenario)));
    }

    private JwtRequestPostProcessor user(String subject, String role) {
        return jwt().jwt(token -> token.subject(subject))
                .authorities(new SimpleGrantedAuthority("ROLE_" + role));
    }
}
