package com.stadiumrush.match.web;

import com.stadiumrush.match.domain.StadiumService;
import com.stadiumrush.match.web.StadiumDtos.CreateStadiumRequest;
import com.stadiumrush.match.web.StadiumDtos.StadiumResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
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
@Tag(name = "Stades")
@RestController
@RequestMapping("/stadiums")
public class StadiumController {

    private final StadiumService service;

    public StadiumController(StadiumService service) {
        this.service = service;
    }

    @Operation(summary = "Les stades avec leurs sections", description = "Rôle ADMIN.")
    @GetMapping
    public List<StadiumResponse> list() {
        return service.list().stream()
                .map(StadiumResponse::from)
                .toList();
    }

    @Operation(summary = "Créer un stade et ses sections", description = "Rôle ADMIN.")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public StadiumResponse create(@Valid @RequestBody CreateStadiumRequest request) {
        return StadiumResponse.from(service.create(request.name(), request.city(), request.toSections()));
    }
}
