package com.stadiumrush.booking.domain;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

// Filet de sécurité F06 : expire les réservations en attente même si Kafka est désactivé
@Component
public class ExpiredBookingScheduler {

    private static final Logger log = LoggerFactory.getLogger(ExpiredBookingScheduler.class);

    private final BookingService bookingService;

    public ExpiredBookingScheduler(BookingService bookingService) {
        this.bookingService = bookingService;
    }

    @Scheduled(fixedDelayString = "${booking.expiry-interval:15s}")
    public void expirePendingBookings() {
        try {
            int count = bookingService.expirePendingBookings();
            if (count > 0) {
                log.info("{} réservation(s) expirée(s) et libérée(s)", count);
            }
        } catch (ObjectOptimisticLockingFailureException e) {
            log.debug("Expiration de réservations reportée : {}", e.getMessage());
        }
    }
}
