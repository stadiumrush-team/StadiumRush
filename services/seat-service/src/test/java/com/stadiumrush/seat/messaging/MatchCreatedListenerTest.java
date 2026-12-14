package com.stadiumrush.seat.messaging;

import com.stadiumrush.seat.domain.MatchSeat;
import com.stadiumrush.seat.domain.SeatService;
import com.stadiumrush.seat.domain.SeatService.SectionLayout;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class MatchCreatedListenerTest {

    private final SeatService service = mock(SeatService.class);
    private final SeatEventPublisher publisher = mock(SeatEventPublisher.class);
    private final MatchCreatedListener listener = new MatchCreatedListener(service, publisher, JsonMapper.builder().build());

    private static final String MESSAGE = """
            {"matchId":7,"sections":[{"code":"A","rowCount":2,"seatsPerRow":10}]}""";

    @Test
    void matchCreatedPreparesTheSeats() {
        when(service.prepareSeats(eq(7L), anyList())).thenReturn(List.of(new MatchSeat(), new MatchSeat()));

        listener.onMatchCreated(MESSAGE);

        verify(service).prepareSeats(7L, List.of(new SectionLayout("A", 2, 10)));
        verify(publisher).seatsPrepared(7L, 2);
    }

    @Test
    void sameEventTwiceDoesNothingTheSecondTime() {
        when(service.isPrepared(7L)).thenReturn(true);

        listener.onMatchCreated(MESSAGE);

        verify(service, never()).prepareSeats(any(), anyList());
        verify(publisher, never()).seatsPrepared(any(), org.mockito.ArgumentMatchers.anyInt());
    }
}
