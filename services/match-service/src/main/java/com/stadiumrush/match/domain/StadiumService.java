package com.stadiumrush.match.domain;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

// Les stades et leurs sections. Un match utilise le plan de son stade pour créer ses places.
@Service
@Transactional
public class StadiumService {

    private final StadiumRepository stadiumRepository;
    private final SectionRepository sectionRepository;

    public StadiumService(StadiumRepository stadiumRepository, SectionRepository sectionRepository) {
        this.stadiumRepository = stadiumRepository;
        this.sectionRepository = sectionRepository;
    }

    @Transactional(readOnly = true)
    public List<StadiumPlan> list() {
        return stadiumRepository.findAllByOrderByNameAsc().stream()
                .map(stadium -> new StadiumPlan(stadium,
                        sectionRepository.findByStadiumIdOrderByCodeAsc(stadium.getId())))
                .toList();
    }

    // La capacité est calculée : c'est le nombre de places qui seront créées pour chaque match
    public StadiumPlan create(String name, String city, List<NewSection> sections) {
        Set<String> codes = new HashSet<>();
        for (NewSection section : sections) {
            if (!codes.add(section.normalizedCode())) {
                throw new IllegalStateException("Section en double : " + section.normalizedCode());
            }
        }

        Stadium stadium = new Stadium();
        stadium.setName(name.trim());
        stadium.setCity(city.trim());
        stadium.setCapacity(sections.stream().mapToInt(s -> s.rowCount() * s.seatsPerRow()).sum());
        Stadium saved = stadiumRepository.save(stadium);

        List<Section> created = sections.stream().map(s -> {
            Section section = new Section();
            section.setCode(s.normalizedCode());
            section.setCategory(s.category().trim());
            section.setRowCount(s.rowCount());
            section.setSeatsPerRow(s.seatsPerRow());
            section.setStadium(saved);
            return section;
        }).toList();
        return new StadiumPlan(saved, sectionRepository.saveAll(created));
    }

    public record NewSection(String code, String category, int rowCount, int seatsPerRow) {

        String normalizedCode() {
            return code.trim().toUpperCase(Locale.ROOT);
        }
    }

    public record StadiumPlan(Stadium stadium, List<Section> sections) {
    }
}
