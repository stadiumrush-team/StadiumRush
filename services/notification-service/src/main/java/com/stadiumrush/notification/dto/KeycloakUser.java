package com.stadiumrush.notification.dto;

public record KeycloakUser(String id, String email, boolean enabled, boolean emailVerified) {}
