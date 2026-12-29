package com.stadiumrush.match.web;

import com.stadiumrush.match.domain.StadiumService;
import com.stadiumrush.match.web.StadiumDtos.CreateStadiumRequest;
import com.stadiumrush.match.web.StadiumDtos.StadiumResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

// API des stades (réservée à l'ADMIN)
@RestController
@RequestMapping("/stadiums")
public class StadiumController {

    private final StadiumService service;

    public StadiumController(StadiumService service) {
        this.service = service;
    }

    // Les stades avec leurs sections
    @GetMapping
    public List<StadiumResponse> list() {
        return service.list().stream()
                .map(StadiumResponse::from)
                .toList();
    }

    // Créer un stade et ses sections
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public StadiumResponse create(@Valid @RequestBody CreateStadiumRequest request) {
        return StadiumResponse.from(service.create(request.name(), request.city(), request.toSections()));
    }
}
