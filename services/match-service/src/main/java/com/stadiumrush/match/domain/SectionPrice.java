package com.stadiumrush.match.domain;

import java.math.BigDecimal;

import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;

@Entity
public class SectionPrice {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(optional = false)
    private Match match;
    @ManyToOne(optional = false, fetch = FetchType.EAGER)
    private Section section;
    private BigDecimal price;
    private String currency;

    protected SectionPrice() {
    }

    SectionPrice(Match match, Section section, BigDecimal price, String currency) {
        this.match = match;
        this.section = section;
        update(price, currency);
    }

    void update(BigDecimal price, String currency) {
        if (price == null || price.signum() <= 0) {
            throw new IllegalArgumentException("Le prix doit être positif");
        }
        this.price = price;
        this.currency = currency == null ? "MAD" : currency;
    }

    public Long getId() { return id; }
    public Section getSection() { return section; }
    public BigDecimal getPrice() { return price; }
    public String getCurrency() { return currency; }
}
