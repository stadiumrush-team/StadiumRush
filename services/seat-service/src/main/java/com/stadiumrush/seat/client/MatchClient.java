package com.stadiumrush.seat.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

import com.stadiumrush.common.events.MatchCreated;

@FeignClient(name = "match-service")
public interface MatchClient {

    @GetMapping("/internal/matches/{id}/layout")
    MatchCreated layout(@PathVariable Long id);
}
