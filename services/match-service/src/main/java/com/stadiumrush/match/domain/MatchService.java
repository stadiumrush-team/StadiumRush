package com.stadiumrush.match.domain;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.stadiumrush.common.web.NotFoundException;
import com.stadiumrush.match.client.BookingClient;
import com.stadiumrush.match.messaging.MatchEvents;
import com.stadiumrush.match.web.MatchDtos.CreateMatchRequest;
import com.stadiumrush.match.web.MatchDtos.DashboardLine;
import com.stadiumrush.match.web.MatchDtos.PriceRequest;
import com.stadiumrush.match.web.MatchDtos.PricingView;
import com.stadiumrush.match.web.MatchDtos.UpdateMatchRequest;

@Service
@Transactional
public class MatchService {

    private final MatchRepository matches;
    private final StadiumRepository stadiums;
    private final SalesReportRepository reports;
    private final MatchEvents events;
    private final BookingClient bookings;

    MatchService(MatchRepository matches, StadiumRepository stadiums, SalesReportRepository reports,
                 MatchEvents events, BookingClient bookings) {
        this.matches = matches;
        this.stadiums = stadiums;
        this.reports = reports;
        this.events = events;
        this.bookings = bookings;
    }

    @Transactional(readOnly = true)
    public List<Match> list(boolean includeDrafts) {
        return includeDrafts ? matches.findAllByOrderByKickoff()
                : matches.findByStatusNotOrderByKickoff(MatchStatus.DRAFT);
    }

    @Transactional(readOnly = true)
    public Match get(Long id, boolean includeDrafts) {
        Match match = get(id);
        if (!includeDrafts && match.getStatus() == MatchStatus.DRAFT) {
            throw new NotFoundException("Match introuvable : " + id);
        }
        return match;
    }

    @Transactional(readOnly = true)
    public Match get(Long id) {
        return matches.findById(id).orElseThrow(() -> new NotFoundException("Match introuvable : " + id));
    }

    @Transactional(readOnly = true)
    public List<Stadium> stadiums() {
        return stadiums.findAll();
    }

    public Match create(CreateMatchRequest request) {
        Stadium stadium = stadium(request.stadiumId());
        Match match = new Match(request.homeTeam(), request.awayTeam(), request.kickoff(), stadium);
        match.setSalesPeriod(request.salesOpenAt(), request.salesCloseAt());
        if (request.prices() != null) {
            request.prices().forEach(p -> match.setPrice(stadium.section(p.sectionCode()), p.price(), p.currency()));
        }
        Match saved = matches.save(match);
        events.publishMatchCreated(saved);
        return saved;
    }

    public Match update(Long id, UpdateMatchRequest request) {
        Match match = get(id);
        Stadium newStadium = request.stadiumId() == null ? null : stadium(request.stadiumId());
        match.update(request.homeTeam(), request.awayTeam(), request.kickoff(), newStadium);
        return match;
    }

    public Match setPrices(Long id, List<PriceRequest> prices) {
        Match match = get(id);
        prices.forEach(p -> match.setPrice(match.getStadium().section(p.sectionCode()), p.price(), p.currency()));
        return match;
    }

    public Match setSalesPeriod(Long id, LocalDateTime openAt, LocalDateTime closeAt) {
        Match match = get(id);
        match.setSalesPeriod(openAt, closeAt);
        return match;
    }

    public Match openSales(Long id) {
        Match match = get(id);
        match.openSales();
        return match;
    }

    public Match closeSales(Long id) {
        Match match = get(id);
        match.closeSales();
        return match;
    }

    @Transactional(readOnly = true)
    public List<DashboardLine> dashboard() {
        return matches.findAllByOrderByKickoff().stream().map(m -> {
            BookingClient.BookingStats s = bookings.stats(m.getId(), null, null);
            return new DashboardLine(m.getId(), m.label(), m.getStatus(), s.soldCount(), s.confirmedRevenue(),
                    s.pendingPayments(), s.cancelledPayments());
        }).toList();
    }

    /** UC8. Spring Batch can take this over later; for now the report is computed on demand. */
    public SalesReport generateReport(Long id, LocalDateTime from, LocalDateTime to) {
        Match match = get(id);
        BookingClient.BookingStats s = bookings.stats(id, from, to);
        return reports.save(new SalesReport(match, LocalDateTime.now(), from, to, s.soldCount(),
                s.confirmedRevenue() == null ? BigDecimal.ZERO : s.confirmedRevenue(),
                s.pendingPayments(), s.cancelledPayments()));
    }

    @Transactional(readOnly = true)
    public List<SalesReport> reports(Long id) {
        return reports.findByMatchIdOrderByGeneratedAtDesc(id);
    }

    @Transactional(readOnly = true)
    public PricingView pricing(Long id, String sectionCode) {
        Match match = get(id);
        SectionPrice price = match.priceFor(sectionCode)
                .orElseThrow(() -> new NotFoundException("Aucun tarif pour la section " + sectionCode));
        return new PricingView(match.getId(), match.label(), match.getStadium().getName(),
                match.isSalesOpen(Instant.now()), sectionCode, price.getPrice(), price.getCurrency());
    }

    private Stadium stadium(Long id) {
        return stadiums.findById(id).orElseThrow(() -> new NotFoundException("Stade introuvable : " + id));
    }
}
