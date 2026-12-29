package com.stadiumrush.match.messaging;

import com.stadiumrush.match.domain.MatchService;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

class SeatsPreparedListenerTest {

    @Test
    void marksTheMatchAsPrepared() {
        MatchService service = mock(MatchService.class);

        new SeatsPreparedListener(service, JsonMapper.builder().build())
                .onSeatsPrepared("{\"matchId\":7,\"createdSeats\":60}");

        verify(service).markSeatsPrepared(7L);
    }
}
