package com.stadiumrush.match.demo;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import com.stadiumrush.match.domain.Match;
import com.stadiumrush.match.domain.MatchRepository;
import com.stadiumrush.match.domain.MatchStatus;
import com.stadiumrush.match.domain.Stadium;
import com.stadiumrush.match.domain.StadiumRepository;
import com.stadiumrush.match.messaging.MatchEvents;

/**
 * Loads two stadiums and three matches on the first start (empty database).
 * Each match is published on Kafka so that Seat Service prepares its seats.
 */
@Component
@ConditionalOnProperty(name = "stadiumrush.demo-data", havingValue = "true", matchIfMissing = true)
class DemoData implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DemoData.class);

    private final StadiumRepository stadiums;
    private final MatchRepository matches;
    private final MatchEvents events;

    DemoData(StadiumRepository stadiums, MatchRepository matches, MatchEvents events) {
        this.stadiums = stadiums;
        this.matches = matches;
        this.events = events;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (stadiums.count() > 0) {
            return;
        }
        Stadium casablanca = new Stadium("Stade Mohammed V", "Casablanca");
        casablanca.addSection("A", "Tribune d'honneur", 3, 8);
        casablanca.addSection("B", "Tribune latérale", 4, 10);
        casablanca.addSection("C", "Virage", 4, 12);
        stadiums.save(casablanca);

        Stadium rabat = new Stadium("Stade Prince Moulay Abdellah", "Rabat");
        rabat.addSection("N", "Tribune nord", 4, 10);
        rabat.addSection("S", "Tribune sud", 4, 10);
        stadiums.save(rabat);

        LocalDate today = LocalDate.now();
        Match derby = match("Raja CA", "Wydad AC", today.plusDays(10), casablanca, MatchStatus.SALES_OPEN,
                "350", "180", "80");
        Match capital = match("AS FAR", "RS Berkane", today.plusDays(17), rabat, MatchStatus.SALES_OPEN,
                "150", "150");
        Match draft = match("FUS Rabat", "MAS Fès", today.plusDays(30), rabat, MatchStatus.DRAFT,
                "120", "120");

        for (Match m : new Match[] {derby, capital, draft}) {
            events.publishMatchCreated(m);
        }
        log.info("Données de démo chargées : 2 stades, 3 matchs");
    }

    private Match match(String home, String away, LocalDate day, Stadium stadium, MatchStatus status,
                        String... prices) {
        Match m = new Match(home, away, LocalDateTime.of(day, LocalTime.of(20, 0)), stadium);
        m.setSalesPeriod(LocalDateTime.now().minusDays(1), LocalDateTime.of(day, LocalTime.of(18, 0)));
        for (int i = 0; i < prices.length; i++) {
            m.setPrice(stadium.getSections().get(i), new BigDecimal(prices[i]), "MAD");
        }
        m.forceStatus(status);
        return matches.save(m);
    }
}
