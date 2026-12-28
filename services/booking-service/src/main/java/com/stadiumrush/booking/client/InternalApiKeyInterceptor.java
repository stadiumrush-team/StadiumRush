package com.stadiumrush.booking.client;

import feign.RequestInterceptor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;

// Ajoute la clé partagée aux appels internes. Sans @Configuration : seuls les clients qui la déclarent l'utilisent.
public class InternalApiKeyInterceptor {

    @Bean
    RequestInterceptor internalApiKeyHeader(@Value("${internal.api-key}") String key) {
        return template -> template.header("X-Internal-Key", key);
    }
}
