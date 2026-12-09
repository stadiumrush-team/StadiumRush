package com.stadiumrush.match.domain;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

@Entity
@Table(uniqueConstraints = @UniqueConstraint(columnNames = {"stadium_id", "code"}))
public class Section {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(optional = false)
    private Stadium stadium;
    private String code;
    private String category;
    private int rowCount;
    private int seatsPerRow;

    protected Section() {
    }

    Section(Stadium stadium, String code, String category, int rowCount, int seatsPerRow) {
        this.stadium = stadium;
        this.code = code;
        this.category = category;
        this.rowCount = rowCount;
        this.seatsPerRow = seatsPerRow;
    }

    public Long getId() { return id; }
    public Stadium getStadium() { return stadium; }
    public String getCode() { return code; }
    public String getCategory() { return category; }
    public int getRowCount() { return rowCount; }
    public int getSeatsPerRow() { return seatsPerRow; }
}
