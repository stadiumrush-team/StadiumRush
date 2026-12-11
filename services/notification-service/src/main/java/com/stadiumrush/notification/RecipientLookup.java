package com.stadiumrush.notification;

import java.util.Optional;
import org.springframework.stereotype.Component;

@Component
class RecipientLookup {
    Optional<String> emailFor(String userId) {
        // Connect this to User Service when its API is available.
        return Optional.empty();
    }
}
