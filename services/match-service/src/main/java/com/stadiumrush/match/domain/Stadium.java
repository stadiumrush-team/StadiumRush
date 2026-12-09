package com.stadiumrush.match.domain;

import java.util.ArrayList;
import java.util.List;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;

@Entity
public class Stadium {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private String name;
    private String city;
    private int capacity;

    @OneToMany(mappedBy = "stadium", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.EAGER)
    @OrderBy("code")
    private List<Section> sections = new ArrayList<>();

    protected Stadium() {
    }

    public Stadium(String name, String city) {
        this.name = name;
        this.city = city;
    }

    public Section addSection(String code, String category, int rowCount, int seatsPerRow) {
        Section section = new Section(this, code, category, rowCount, seatsPerRow);
        sections.add(section);
        capacity += rowCount * seatsPerRow;
        return section;
    }

    public Section section(String code) {
        return sections.stream().filter(s -> s.getCode().equals(code)).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Section inconnue : " + code));
    }

    public Long getId() { return id; }
    public String getName() { return name; }
    public String getCity() { return city; }
    public int getCapacity() { return capacity; }
    public List<Section> getSections() { return sections; }
}
