package com.stadiumrush.notification;

import com.stadiumrush.notification.client.KeycloakClient;

import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class KeycloakClientTest {
    @Test
    void usesServiceTokenAndOnlyReturnsVerifiedAddressesForTheRequestedUser() throws Exception {
        var server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/realms/stadiumrush/protocol/openid-connect/token", exchange -> {
            var body = new String(exchange.getRequestBody().readAllBytes());
            byte[] response = "{\"access_token\":\"test\",\"expires_in\":60}".getBytes();
            exchange.getResponseHeaders().set("Content-Type", "application/json");
            exchange.sendResponseHeaders(body.contains("grant_type=client_credentials") ? 200 : 400, response.length);
            exchange.getResponseBody().write(response);
            exchange.close();
        });
        server.createContext("/admin/realms/stadiumrush/users/", exchange -> {
            String id = exchange.getRequestURI().getPath().endsWith("/1") ? "1" : "2";
            byte[] response = """
                    {"id":"%s","email":"fan@example.org","enabled":true,"emailVerified":%s,"username":"fan"}
                    """.formatted(id, id.equals("1")).getBytes();
            exchange.getResponseHeaders().set("Content-Type", "application/json");
            boolean authorized = "Bearer test".equals(exchange.getRequestHeaders().getFirst("Authorization"));
            exchange.sendResponseHeaders(authorized ? 200 : 403, response.length);
            exchange.getResponseBody().write(response);
            exchange.close();
        });
        server.start();
        try {
            var lookup = new KeycloakClient("http://127.0.0.1:" + server.getAddress().getPort(),
                    "stadiumrush", "notification-service", "test");
            assertEquals("fan@example.org", lookup.emailFor("1").orElseThrow());
            assertTrue(lookup.emailFor("2").isEmpty());
        } finally {
            server.stop(0);
        }
    }
}
