package com.stadiumrush.match.web;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import com.stadiumrush.match.domain.Match;
import com.stadiumrush.match.domain.MatchStatus;
import com.stadiumrush.match.domain.Section;
import com.stadiumrush.match.domain.Stadium;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public final class MatchDtos {

    private MatchDtos() {
    }

    public record SectionView(String code, String category, int rowCount, int seatsPerRow) {
        static SectionView of(Section s) {
            return new SectionView(s.getCode(), s.getCategory(), s.getRowCount(), s.getSeatsPerRow());
        }
    }

    public record StadiumView(Long id, String name, String city, int capacity, List<SectionView> sections) {
        public static StadiumView of(Stadium s) {
            return new StadiumView(s.getId(), s.getName(), s.getCity(), s.getCapacity(),
                    s.getSections().stream().map(SectionView::of).toList());
        }
    }

    public record PriceView(String sectionCode, String category, BigDecimal price, String currency) {
    }

    public record MatchView(Long id, String homeTeam, String awayTeam, LocalDateTime kickoff,
                            Long stadiumId, String stadiumName, String city,
                            LocalDateTime salesOpenAt, LocalDateTime salesCloseAt,
                            MatchStatus status, boolean salesOpenNow, boolean seatsPrepared,
                            List<PriceView> prices) {
        public static MatchView of(Match m, boolean salesOpenNow) {
            return new MatchView(m.getId(), m.getHomeTeam(), m.getAwayTeam(), m.getKickoff(),
                    m.getStadium().getId(), m.getStadium().getName(), m.getStadium().getCity(),
                    m.getSalesOpenAt(), m.getSalesCloseAt(), m.getStatus(), salesOpenNow, m.isSeatsPrepared(),
                    m.getPrices().stream()
                            .map(p -> new PriceView(p.getSection().getCode(), p.getSection().getCategory(),
                                    p.getPrice(), p.getCurrency()))
                            .toList());
        }
    }

    public record PriceRequest(@NotBlank String sectionCode, @NotNull @Positive BigDecimal price, String currency) {
    }

    public record CreateMatchRequest(@NotBlank String homeTeam, @NotBlank String awayTeam,
                                     @NotNull LocalDateTime kickoff, @NotNull Long stadiumId,
                                     LocalDateTime salesOpenAt, LocalDateTime salesCloseAt,
                                     List<@Valid PriceRequest> prices) {
    }

    public record UpdateMatchRequest(@NotBlank String homeTeam, @NotBlank String awayTeam,
                                     @NotNull LocalDateTime kickoff, Long stadiumId) {
    }

    public record SalesPeriodRequest(LocalDateTime salesOpenAt, LocalDateTime salesCloseAt) {
    }

    public record ReportRequest(LocalDateTime periodStart, LocalDateTime periodEnd) {
    }

    /** Live figures for the admin sales dashboard. */
    public record DashboardLine(Long matchId, String label, MatchStatus status, int soldCount,
                                BigDecimal confirmedRevenue, int pendingPayments, int cancelledPayments) {
    }

    /** Internal: what Booking Service needs to price a seat and check RG06. */
    public record PricingView(Long matchId, String matchLabel, String stadiumName, boolean salesOpen,
                              String sectionCode, BigDecimal price, String currency) {
    }
}
