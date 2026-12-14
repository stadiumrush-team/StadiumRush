package com.stadiumrush.seat.domain;

import com.stadiumrush.seat.domain.SeatService.SectionLayout;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class SeatServiceTest {

    private MatchSeatRepository repository;
    private SeatService service;

    @BeforeEach
    void setUp() {
        repository = mock(MatchSeatRepository.class);
        when(repository.saveAll(anyList())).thenAnswer(invocation -> invocation.getArgument(0));
        service = new SeatService(repository);
    }

    @Test
    void prepareSeatsCreatesNumberedSeatsForEachSection() {
        List<MatchSeat> seats = service.prepareSeats(1L, List.of(
                new SectionLayout("A", 2, 3),
                new SectionLayout("B", 1, 4)));

        assertThat(seats).hasSize(10);
        assertThat(seats.getFirst().getLabel()).isEqualTo("Section A, rang A, place 1");
        assertThat(seats.get(5).getLabel()).isEqualTo("Section A, rang B, place 3");
        assertThat(seats).allMatch(s -> s.getStatus() == SeatStatus.AVAILABLE && s.getMatchId() == 1L);
    }

    @Test
    void prepareSeatsTwiceIsRefused() {
        when(repository.existsByMatchId(1L)).thenReturn(true);

        assertThatThrownBy(() -> service.prepareSeats(1L, List.of(new SectionLayout("A", 1, 1))))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void duplicateSectionIsRefused() {
        assertThatThrownBy(() -> service.prepareSeats(1L, List.of(
                new SectionLayout("A", 1, 1),
                new SectionLayout("A", 1, 1))))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void rowLabels() {
        assertThat(SeatService.rowLabel(0)).isEqualTo("A");
        assertThat(SeatService.rowLabel(25)).isEqualTo("Z");
        assertThat(SeatService.rowLabel(26)).isEqualTo("AA");
    }

    @Test
    void occupancyCountsExpiredLocksAsAvailable() {
        List<MatchSeat> seats = service.prepareSeats(2L, List.of(
                new SectionLayout("A", 1, 3),
                new SectionLayout("B", 1, 2)));
        seats.get(0).setStatus(SeatStatus.LOCKED);
        seats.get(0).setReservationId(UUID.randomUUID());
        seats.get(0).setLockExpiresAt(LocalDateTime.now().plusMinutes(5));
        seats.get(1).setStatus(SeatStatus.SOLD);
        seats.get(3).setStatus(SeatStatus.LOCKED);
        seats.get(3).setLockExpiresAt(LocalDateTime.now().minusMinutes(1));
        when(repository.findByMatchIdOrderBySectionCodeAscRowLabelAscSeatNumberAsc(2L)).thenReturn(seats);

        SeatService.Occupancy occupancy = service.getOccupancy(2L);

        assertThat(occupancy.total()).containsEntry(SeatStatus.AVAILABLE, 3L)
                .containsEntry(SeatStatus.LOCKED, 1L)
                .containsEntry(SeatStatus.SOLD, 1L);
        assertThat(occupancy.bySection().get("B")).containsEntry(SeatStatus.AVAILABLE, 2L);
    }

    @Test
    void planOfMatchWithoutSeatsIsNotFound() {
        assertThatThrownBy(() -> service.getPlan(3L)).isInstanceOf(IllegalArgumentException.class);
    }
}
