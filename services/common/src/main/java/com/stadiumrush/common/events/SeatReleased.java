package com.stadiumrush.common.events;

import java.util.UUID;

/** Published by Seat Service when an expired lock is released (RG05). */
public record SeatReleased(UUID eventId, Long matchId, Long seatId, UUID reservationId) {
}
