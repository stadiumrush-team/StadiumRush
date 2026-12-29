package com.stadiumrush.notification.controller;

import com.stadiumrush.notification.client.KeycloakClient;
import com.stadiumrush.notification.model.TicketIssued;
import com.stadiumrush.notification.service.NotificationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:notification_security",
        "spring.rabbitmq.listener.simple.auto-startup=false",
        "spring.mail.host=localhost",
        "notification.keycloak-url=http://localhost:8180",
        "notification.realm=stadiumrush",
        "notification.client-id=notification-service",
        "notification.client-secret=unused",
        "notification.mail-from=sender@example.invalid",
        "notification.matches-url=http://localhost:8081",
        "notification.tickets-url=http://localhost:8085",
        "notification.delivery-ms=3600000"
})
class NotificationSecurityTest {
    @Autowired
    private WebApplicationContext context;
    @Autowired
    private NotificationService notifications;
    @MockitoBean
    private KeycloakClient recipients;
    @MockitoBean
    private JwtDecoder jwtDecoder;
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        notifications.register(new TicketIssued("sara", "SR-1"));
        notifications.register(new TicketIssued("karim", "SR-2"));
    }

    // The documentation needs no token
    @Test
    void swaggerIsPublic() throws Exception {
        mvc.perform(get("/swagger-ui/index.html")).andExpect(status().isOk());
        mvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.info.title").value("Notification Service"))
                .andExpect(jsonPath("$.paths['/notifications/me']").exists());
    }

    @Test
    void customersOnlySeeTheirOwnEmails() throws Exception {
        mvc.perform(get("/notifications/me")).andExpect(status().isUnauthorized());
        mvc.perform(get("/notifications/me").with(user("sara", "CLIENT")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].ticketNumber").value("SR-1"));
    }

    @Test
    void onlyAdminsSeeTheHistoryAndRetry() throws Exception {
        mvc.perform(get("/notifications/admin").with(user("sara", "CLIENT"))).andExpect(status().isForbidden());
        mvc.perform(post("/notifications/admin/SR-1/retry").with(user("sara", "CLIENT")))
                .andExpect(status().isForbidden());

        mvc.perform(get("/notifications/admin").with(user("admin", "ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2));
        mvc.perform(post("/notifications/admin/SR-1/retry").with(user("admin", "ADMIN")))
                .andExpect(status().isAccepted());
        mvc.perform(post("/notifications/admin/SR-404/retry").with(user("admin", "ADMIN")))
                .andExpect(status().isConflict());
    }

    @Test
    void healthStaysPublic() throws Exception {
        mvc.perform(get("/notifications/health")).andExpect(status().isOk());
    }

    private static RequestPostProcessor user(String id, String role) {
        return jwt().jwt(token -> token.subject(id)).authorities(new SimpleGrantedAuthority("ROLE_" + role));
    }
}
