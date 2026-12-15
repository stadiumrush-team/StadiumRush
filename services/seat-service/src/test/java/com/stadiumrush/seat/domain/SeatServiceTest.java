package com.stadiumrush.seat.domain;

import com.stadiumrush.seat.domain.SeatService.SectionLayout;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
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
        service = new SeatService(repository, 5);
        when(repository.saveAndFlush(org.mockito.ArgumentMatchers.any())).thenAnswer(invocation -> invocation.getArgument(0));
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

    private MatchSeat seat(Long id) {
        MatchSeat seat = new MatchSeat();
        seat.setId(id);
        seat.setMatchId(1L);
        seat.setSectionCode("A");
        seat.setRowLabel("A");
        seat.setSeatNumber(1);
        when(repository.findById(id)).thenReturn(Optional.of(seat));
        return seat;
    }

    @Test
    void lockAvailableSeatForFiveMinutes() {
        seat(10L);
        UUID reservation = UUID.randomUUID();

        MatchSeat locked = service.lockSeat(10L, 1L, reservation);

        assertThat(locked.getStatus()).isEqualTo(SeatStatus.LOCKED);
        assertThat(locked.getReservationId()).isEqualTo(reservation);
        assertThat(locked.getLockExpiresAt()).isBetween(
                LocalDateTime.now().plusMinutes(4), LocalDateTime.now().plusMinutes(5));
    }

    @Test
    void lockSeatHeldByAnotherReservationIsRefused() {
        seat(11L);
        service.lockSeat(11L, 1L, UUID.randomUUID());

        assertThatThrownBy(() -> service.lockSeat(11L, 1L, UUID.randomUUID()))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void lockSeatOfAnotherMatchIsRefused() {
        seat(12L);

        assertThatThrownBy(() -> service.lockSeat(12L, 99L, UUID.randomUUID()))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void lockSeatWhoseLockExpiredSucceeds() {
        MatchSeat seat = seat(13L);
        seat.setStatus(SeatStatus.LOCKED);
        seat.setReservationId(UUID.randomUUID());
        seat.setLockExpiresAt(LocalDateTime.now().minusSeconds(1));
        UUID reservation = UUID.randomUUID();

        assertThat(service.lockSeat(13L, 1L, reservation).getReservationId()).isEqualTo(reservation);
    }

    @Test
    void confirmByHolderSellsTheSeat() {
        seat(14L);
        UUID reservation = UUID.randomUUID();
        service.lockSeat(14L, 1L, reservation);

        MatchSeat sold = service.confirmSeat(14L, reservation);

        assertThat(sold.getStatus()).isEqualTo(SeatStatus.SOLD);
        assertThatThrownBy(() -> service.lockSeat(14L, 1L, UUID.randomUUID()))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void confirmAfterExpiryIsRefused() {
        MatchSeat seat = seat(15L);
        UUID reservation = UUID.randomUUID();
        seat.setStatus(SeatStatus.LOCKED);
        seat.setReservationId(reservation);
        seat.setLockExpiresAt(LocalDateTime.now().minusSeconds(1));

        assertThatThrownBy(() -> service.confirmSeat(15L, reservation)).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void releaseOnlyByHolder() {
        seat(16L);
        UUID reservation = UUID.randomUUID();
        service.lockSeat(16L, 1L, reservation);

        assertThat(service.releaseSeat(16L, UUID.randomUUID()).getStatus()).isEqualTo(SeatStatus.LOCKED);
        assertThat(service.releaseSeat(16L, reservation).getStatus()).isEqualTo(SeatStatus.AVAILABLE);
    }

    @Test
    void releaseExpiredLocksFreesTheSeats() {
        MatchSeat seat = seat(17L);
        seat.setStatus(SeatStatus.LOCKED);
        seat.setReservationId(UUID.randomUUID());
        seat.setLockExpiresAt(LocalDateTime.now().minusSeconds(1));
        when(repository.findByStatusAndLockExpiresAtLessThanEqual(
                org.mockito.ArgumentMatchers.eq(SeatStatus.LOCKED), org.mockito.ArgumentMatchers.any()))
                .thenReturn(List.of(seat));

        UUID holder = seat.getReservationId();
        List<SeatService.ReleasedSeat> released = service.releaseExpiredLocks();

        assertThat(released).hasSize(1);
        assertThat(released.getFirst().reservationId()).isEqualTo(holder);
        assertThat(seat.getStatus()).isEqualTo(SeatStatus.AVAILABLE);
        assertThat(seat.getReservationId()).isNull();
        assertThat(seat.getLockExpiresAt()).isNull();
    }
}
