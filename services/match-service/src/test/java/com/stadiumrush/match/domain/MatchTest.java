package com.stadiumrush.match.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.time.LocalDateTime;

import org.junit.jupiter.api.Test;

class MatchTest {

    private final Match match = new Match("Raja CA", "Wydad AC", LocalDateTime.now().plusDays(10),
            new Stadium("Stade Mohammed V", "Casablanca"));

    @Test
    void salesCannotOpenBeforeSeatsArePrepared() {
        assertThatThrownBy(match::openSales).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void salesAreOpenOnlyInsideTheSalesPeriod() {
        match.forceStatus(MatchStatus.SALES_OPEN);
        match.setSalesPeriod(LocalDateTime.now().plusDays(1), LocalDateTime.now().plusDays(2));
        assertThat(match.isSalesOpen(Instant.now())).isFalse();

        match.setSalesPeriod(LocalDateTime.now().minusDays(1), LocalDateTime.now().plusDays(1));
        assertThat(match.isSalesOpen(Instant.now())).isTrue();

        match.closeSales();
        assertThat(match.isSalesOpen(Instant.now())).isFalse();
    }

    @Test
    void salesPeriodMustEndAfterItStarts() {
        LocalDateTime t = LocalDateTime.now();
        assertThatThrownBy(() -> match.setSalesPeriod(t, t.minusHours(1)))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
