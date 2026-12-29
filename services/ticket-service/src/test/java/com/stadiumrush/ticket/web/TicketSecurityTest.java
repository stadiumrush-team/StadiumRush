package com.stadiumrush.ticket.web;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// Sécurité activée, comme avec Keycloak : deux rôles, CLIENT et ADMIN
@SpringBootTest(properties = "ticket.security.enabled=true")
class TicketSecurityTest {

    @Autowired
    private WebApplicationContext context;

    @MockitoBean
    private JwtDecoder jwtDecoder;

    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
    }

    // La documentation se lit sans jeton
    @Test
    void swaggerIsPublic() throws Exception {
        mvc.perform(get("/swagger-ui/index.html")).andExpect(status().isOk());
        mvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.info.title").value("Ticket Service"))
                .andExpect(jsonPath("$.paths['/tickets/validate']").exists());
    }

    @Test
    void onlyAdminValidatesTickets() throws Exception {
        mvc.perform(validate()).andExpect(status().isUnauthorized());
        mvc.perform(validate().with(role("CLIENT"))).andExpect(status().isForbidden());
        // L'administrateur passe : la requête atteint le service, qui ne connaît pas ce billet
        mvc.perform(validate().with(role("ADMIN"))).andExpect(status().isNotFound());
    }

    @Test
    void clientSeesTheirTickets() throws Exception {
        mvc.perform(get("/tickets/me")).andExpect(status().isUnauthorized());
        mvc.perform(get("/tickets/me").with(role("CLIENT"))).andExpect(status().isOk());
    }

    private static MockHttpServletRequestBuilder validate() {
        return post("/tickets/validate")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"code\": \"SR-INCONNU\"}");
    }

    private static RequestPostProcessor role(String name) {
        return jwt().authorities(new SimpleGrantedAuthority("ROLE_" + name));
    }
}
