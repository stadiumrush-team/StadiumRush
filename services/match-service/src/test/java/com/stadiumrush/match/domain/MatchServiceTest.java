package com.stadiumrush.match.domain;

import com.stadiumrush.match.messaging.MatchEventPublisher;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class MatchServiceTest {

    private final MatchRepository matches = mock(MatchRepository.class);
    private final SectionRepository sections = mock(SectionRepository.class);
    private final SectionPriceRepository prices = mock(SectionPriceRepository.class);
    private final MatchService service = new MatchService(matches, mock(StadiumRepository.class), sections, prices,
            mock(MatchEventPublisher.class));

    private final LocalDateTime kickoff = LocalDateTime.now().plusDays(30);
    private final Match match = new Match();
    private final Section sectionA = section(1L, "A");
    private final Section sectionB = section(2L, "B");

    @BeforeEach
    void setUp() {
        Stadium stadium = new Stadium();
        stadium.setId(5L);
        match.setId(7L);
        match.setStadium(stadium);
        match.setKickoff(kickoff);
        when(matches.findById(7L)).thenReturn(Optional.of(match));
        when(matches.save(any())).thenAnswer(call -> call.getArgument(0));
        when(sections.findByStadiumIdOrderByCodeAsc(5L)).thenReturn(List.of(sectionA, sectionB));
        when(prices.findByMatchId(7L)).thenReturn(List.of(price(sectionA, "150"), price(sectionB, "80")));
    }

    @Test
    void doesNotOpenSalesWithoutPeriod() {
        assertThatThrownBy(() -> service.openSales(7L))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("période de vente");
        assertThat(match.getStatus()).isEqualTo(MatchStatus.DRAFT);
    }

    @Test
    void doesNotOpenSalesWhenASectionHasNoPrice() {
        service.defineSalesPeriod(7L, LocalDateTime.now(), kickoff.minusHours(1));
        when(prices.findByMatchId(7L)).thenReturn(List.of(price(sectionA, "150")));

        assertThatThrownBy(() -> service.openSales(7L)).hasMessage("Tarif manquant pour la section B");
        assertThat(match.getStatus()).isEqualTo(MatchStatus.DRAFT);
    }

    @Test
    void opensClosesAndReopensSales() {
        service.defineSalesPeriod(7L, LocalDateTime.now(), kickoff.minusHours(1));

        assertThat(service.openSales(7L).getStatus()).isEqualTo(MatchStatus.SALES_OPEN);
        assertThatThrownBy(() -> service.openSales(7L)).isInstanceOf(IllegalStateException.class);
        assertThat(service.closeSales(7L).getStatus()).isEqualTo(MatchStatus.SALES_CLOSED);
        assertThat(service.openSales(7L).getStatus()).isEqualTo(MatchStatus.SALES_OPEN);
    }

    @Test
    void salesCloseBeforeKickoff() {
        assertThatThrownBy(() -> service.defineSalesPeriod(7L, LocalDateTime.now(), kickoff.plusMinutes(1)))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("coup d'envoi");
    }

    private static Section section(Long id, String code) {
        Section section = new Section();
        section.setId(id);
        section.setCode(code);
        return section;
    }

    private static SectionPrice price(Section section, String amount) {
        SectionPrice price = new SectionPrice();
        price.setSection(section);
        price.setPrice(new BigDecimal(amount));
        price.setCurrency("MAD");
        return price;
    }
}
