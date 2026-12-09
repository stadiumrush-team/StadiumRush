package com.stadiumrush.match.demo;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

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
 * Loads a realistic Botola Pro calendar on the first start (empty database): six Moroccan stadiums and
 * twelve matches spread around today (finished, sales closed, sales open, draft).
 * Each match is published on Kafka so that Seat Service prepares its seats.
 *
 * Sections keep the real stand names, but with few seats, so that the seat plan stays readable.
 * Section codes always follow the same order: A presidential, B covered, C side stand, D and E ends.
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

    /** Prices in MAD for sections A, B, C, D (and E, which takes the price of D). */
    private record Tariff(String presidential, String covered, String side, String end) {
        String forSection(String code) {
            return switch (code) {
                case "A" -> presidential;
                case "B" -> covered;
                case "C" -> side;
                default -> end;
            };
        }
    }

    private static final Tariff CLASSICO = new Tariff("500", "200", "100", "50");
    private static final Tariff BIG_MATCH = new Tariff("350", "150", "80", "40");
    private static final Tariff STANDARD = new Tariff("250", "120", "70", "40");
    private static final Tariff SMALL = new Tariff("200", "100", "60", "30");

    @Override
    public void run(ApplicationArguments args) {
        if (stadiums.count() > 0) {
            return;
        }

        Stadium casablanca = new Stadium("Stade Mohammed V", "Casablanca");
        casablanca.addSection("A", "Tribune présidentielle", 2, 10);
        casablanca.addSection("B", "Tribune couverte", 4, 12);
        casablanca.addSection("C", "Tribune latérale", 5, 14);
        casablanca.addSection("D", "Virage nord", 5, 14);
        casablanca.addSection("E", "Virage sud", 5, 14);
        stadiums.save(casablanca);

        Stadium rabat = new Stadium("Stade Prince Moulay Abdellah", "Rabat");
        rabat.addSection("A", "Tribune présidentielle", 2, 10);
        rabat.addSection("B", "Tribune couverte", 4, 12);
        rabat.addSection("C", "Tribune latérale", 5, 12);
        rabat.addSection("D", "Virage nord", 5, 12);
        rabat.addSection("E", "Virage sud", 5, 12);
        stadiums.save(rabat);

        Stadium tanger = new Stadium("Stade Ibn Batouta", "Tanger");
        tanger.addSection("A", "Tribune présidentielle", 2, 10);
        tanger.addSection("B", "Tribune couverte", 4, 12);
        tanger.addSection("C", "Tribune latérale", 5, 12);
        tanger.addSection("D", "Virage", 5, 14);
        stadiums.save(tanger);

        Stadium marrakech = new Stadium("Grand Stade de Marrakech", "Marrakech");
        marrakech.addSection("A", "Tribune présidentielle", 2, 8);
        marrakech.addSection("B", "Tribune couverte", 4, 10);
        marrakech.addSection("C", "Tribune latérale", 4, 12);
        marrakech.addSection("D", "Virage", 5, 12);
        stadiums.save(marrakech);

        Stadium agadir = new Stadium("Stade Adrar", "Agadir");
        agadir.addSection("A", "Tribune présidentielle", 2, 8);
        agadir.addSection("B", "Tribune couverte", 4, 10);
        agadir.addSection("C", "Tribune latérale", 4, 12);
        agadir.addSection("D", "Virage", 4, 12);
        stadiums.save(agadir);

        Stadium fes = new Stadium("Complexe sportif de Fès", "Fès");
        fes.addSection("A", "Tribune présidentielle", 2, 8);
        fes.addSection("B", "Tribune couverte", 3, 10);
        fes.addSection("C", "Tribune latérale", 4, 12);
        fes.addSection("D", "Virage", 5, 12);
        stadiums.save(fes);

        LocalDate today = LocalDate.now();
        List<Match> created = List.of(
                // Already played: sales ended before kickoff.
                match("Wydad AC", "AS FAR", today.minusDays(14), 20, casablanca, MatchStatus.FINISHED, BIG_MATCH),
                match("IR Tanger", "MAS Fès", today.minusDays(7), 19, tanger, MatchStatus.FINISHED, STANDARD),
                // Kickoff in the coming days: the administrator has closed sales.
                match("HUS Agadir", "Olympique Dcheira", today.plusDays(1), 19, agadir, MatchStatus.SALES_CLOSED, SMALL),
                match("KAC Marrakech", "OC Safi", today.plusDays(2), 17, marrakech, MatchStatus.SALES_CLOSED, SMALL),
                // On sale now.
                match("AS FAR", "RS Berkane", today.plusDays(5), 20, rabat, MatchStatus.SALES_OPEN, BIG_MATCH),
                match("MAS Fès", "Raja CA", today.plusDays(8), 19, fes, MatchStatus.SALES_OPEN, STANDARD),
                match("Raja CA", "Wydad AC", today.plusDays(10), 20, casablanca, MatchStatus.SALES_OPEN, CLASSICO),
                match("IR Tanger", "Wydad AC", today.plusDays(12), 21, tanger, MatchStatus.SALES_OPEN, STANDARD),
                match("Wydad AC", "HUS Agadir", today.plusDays(16), 20, casablanca, MatchStatus.SALES_OPEN, BIG_MATCH),
                match("KAC Marrakech", "AS FAR", today.plusDays(19), 19, marrakech, MatchStatus.SALES_OPEN, STANDARD),
                // Being prepared by the administrator: not visible to clients.
                match("Raja CA", "RS Berkane", today.plusDays(30), 20, casablanca, MatchStatus.DRAFT, BIG_MATCH),
                match("Olympique Dcheira", "IR Tanger", today.plusDays(33), 17, agadir, MatchStatus.DRAFT, SMALL));

        created.forEach(events::publishMatchCreated);
        log.info("Données de démo chargées : {} stades, {} matchs", stadiums.count(), created.size());
    }

    private Match match(String home, String away, LocalDate day, int hour, Stadium stadium, MatchStatus status,
                        Tariff tariff) {
        LocalDateTime kickoff = LocalDateTime.of(day, LocalTime.of(hour, 0));
        Match m = new Match(home, away, kickoff, stadium);
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime closeAt = kickoff.minusHours(2);
        LocalDateTime openAt = switch (status) {
            case DRAFT -> kickoff.minusDays(14);
            case SALES_OPEN -> now.minusDays(3);
            case SALES_CLOSED, FINISHED -> kickoff.minusDays(21);
        };
        if (status == MatchStatus.SALES_CLOSED) {
            // Closed early by the administrator, before the planned end of sales.
            closeAt = now.minusHours(1);
        }
        m.setSalesPeriod(openAt, closeAt);
        stadium.getSections().forEach(s -> m.setPrice(s, new BigDecimal(tariff.forSection(s.getCode())), "MAD"));
        m.forceStatus(status);
        return matches.save(m);
    }
}
