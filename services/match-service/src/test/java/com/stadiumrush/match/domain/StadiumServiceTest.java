package com.stadiumrush.match.domain;

import com.stadiumrush.match.domain.StadiumService.NewSection;
import com.stadiumrush.match.domain.StadiumService.StadiumPlan;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class StadiumServiceTest {

    private final StadiumRepository stadiums = mock(StadiumRepository.class);
    private final SectionRepository sections = mock(SectionRepository.class);
    private final StadiumService service = new StadiumService(stadiums, sections);

    @Test
    void capacityIsTheNumberOfSeats() {
        when(stadiums.save(any())).thenAnswer(call -> call.getArgument(0));
        when(sections.saveAll(anyList())).thenAnswer(call -> call.getArgument(0));

        StadiumPlan plan = service.create(" Stade Mohammed V ", "Casablanca", List.of(
                new NewSection("a", "Tribune", 4, 15),
                new NewSection("B", "Virage", 5, 10)));

        assertThat(plan.stadium().getName()).isEqualTo("Stade Mohammed V");
        assertThat(plan.stadium().getCapacity()).isEqualTo(110);
        assertThat(plan.sections()).extracting(Section::getCode).containsExactly("A", "B");
    }

    @Test
    void refusesTheSameSectionTwice() {
        assertThatThrownBy(() -> service.create("Stade", "Rabat", List.of(
                new NewSection("A", "Tribune", 1, 1),
                new NewSection(" a", "Virage", 1, 1))))
                .hasMessage("Section en double : A");
        verifyNoInteractions(stadiums, sections);
    }
}
