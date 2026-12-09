package com.stadiumrush.common.events;

import java.util.UUID;

public record SeatsPrepared(UUID eventId, Long matchId, int seatCount) {
}
