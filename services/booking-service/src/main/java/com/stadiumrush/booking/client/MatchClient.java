package com.stadiumrush.booking.client;

import java.math.BigDecimal;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

@FeignClient(name = "match-service")
public interface MatchClient {

    @GetMapping("/internal/matches/{id}/pricing")
    Pricing pricing(@PathVariable Long id, @RequestParam String sectionCode);

    record Pricing(Long matchId, String matchLabel, String stadiumName, boolean salesOpen, String sectionCode,
                   BigDecimal price, String currency) {
    }
}
