package com.stadiumrush.seat.domain;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

// RG05 : libère régulièrement les places dont le blocage de 5 minutes a expiré
@Component
public class ExpiredLockScheduler {

    private static final Logger log = LoggerFactory.getLogger(ExpiredLockScheduler.class);

    private final SeatService service;

    public ExpiredLockScheduler(SeatService service) {
        this.service = service;
    }

    // Toutes les 15 secondes par défaut
    @Scheduled(fixedDelayString = "${seat.release-interval:15s}")
    public void releaseExpiredLocks() {
        try {
            int released = service.releaseExpiredLocks().size();
            if (released > 0) {
                log.info("{} place(s) libérée(s) après expiration du blocage", released);
            }
        } catch (ObjectOptimisticLockingFailureException e) {
            // Une place a changé pendant le passage (par exemple re-bloquée) : on réessaiera au prochain passage
            log.debug("Libération des blocages expirés reportée : {}", e.getMessage());
        }
    }
}
