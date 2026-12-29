package com.stadiumrush.match.web;

import com.stadiumrush.match.domain.Section;
import com.stadiumrush.match.domain.StadiumService.NewSection;
import com.stadiumrush.match.domain.StadiumService.StadiumPlan;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.util.List;

public final class StadiumDtos {

    private StadiumDtos() {
    }

    // Ce que l'admin envoie pour créer un stade
    public record CreateStadiumRequest(
            @NotBlank @Size(max = 100) String name,
            @NotBlank @Size(max = 100) String city,
            @NotEmpty @Size(max = 26) List<@Valid SectionRequest> sections) {

        public List<NewSection> toSections() {
            return sections.stream()
                    .map(s -> new NewSection(s.code(), s.category(), s.rowCount(), s.seatsPerRow()))
                    .toList();
        }
    }

    // Une section : rowCount rangs de seatsPerRow places
    public record SectionRequest(
            @NotBlank @Size(max = 5) String code,
            @NotBlank @Size(max = 50) String category,
            @Positive @Max(50) int rowCount,
            @Positive @Max(50) int seatsPerRow) {
    }

    public record StadiumResponse(
            Long id,
            String name,
            String city,
            int capacity,
            List<SectionResponse> sections) {

        public static StadiumResponse from(StadiumPlan plan) {
            return new StadiumResponse(
                    plan.stadium().getId(),
                    plan.stadium().getName(),
                    plan.stadium().getCity(),
                    plan.stadium().getCapacity(),
                    plan.sections().stream().map(SectionResponse::from).toList());
        }
    }

    public record SectionResponse(
            Long id,
            String code,
            String category,
            int rowCount,
            int seatsPerRow) {

        public static SectionResponse from(Section section) {
            return new SectionResponse(section.getId(), section.getCode(), section.getCategory(),
                    section.getRowCount(), section.getSeatsPerRow());
        }
    }
}
