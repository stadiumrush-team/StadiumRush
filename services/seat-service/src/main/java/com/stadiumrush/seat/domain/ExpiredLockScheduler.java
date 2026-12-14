package com.stadiumrush.seat.domain;

import com.stadiumrush.seat.messaging.SeatEventPublisher;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.List;

// RG05 : libère régulièrement les places dont le blocage de 5 minutes a expiré
@Component
public class ExpiredLockScheduler {

    private static final Logger log = LoggerFactory.getLogger(ExpiredLockScheduler.class);

    private final SeatService service;
    private final ObjectProvider<SeatEventPublisher> publisher;

    public ExpiredLockScheduler(SeatService service, ObjectProvider<SeatEventPublisher> publisher) {
        this.service = service;
        this.publisher = publisher;
    }

    // Toutes les 15 secondes par défaut
    @Scheduled(fixedDelayString = "${seat.release-interval:15s}")
    public void releaseExpiredLocks() {
        try {
            List<SeatService.ReleasedSeat> released = service.releaseExpiredLocks();
            if (!released.isEmpty()) {
                log.info("{} place(s) libérée(s) après expiration du blocage", released.size());
            }
            // Si Kafka est activé, on prévient les autres services (Booking) que la place est libre
            publisher.ifAvailable(p -> released.forEach(r -> p.seatReleased(r.seat(), r.reservationId())));
        } catch (ObjectOptimisticLockingFailureException e) {
            // Une place a changé pendant le passage (par exemple re-bloquée) : on réessaiera au prochain passage
            log.debug("Libération des blocages expirés reportée : {}", e.getMessage());
        }
    }
}
