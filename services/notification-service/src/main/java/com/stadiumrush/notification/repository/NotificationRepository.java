package com.stadiumrush.notification.repository;

import com.stadiumrush.notification.model.Notification;
import java.time.Instant;
import java.util.List;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class NotificationRepository {
    private final JdbcTemplate database;

    public NotificationRepository(JdbcTemplate database) {
        this.database = database;
    }

    public void saveIfNew(String ticketNumber, String userId) {
        try {
            database.update("INSERT INTO confirmations(ticket_code, user_id) VALUES (?, ?)",
                    ticketNumber, userId);
        } catch (DuplicateKeyException alreadySaved) {
            // RabbitMQ can deliver the same ticket again. Keep the original delivery state.
        }
    }

    public boolean exists(String ticketNumber) {
        int count = database.queryForObject(
                "SELECT COUNT(*) FROM confirmations WHERE ticket_code = ?", Integer.class, ticketNumber);
        return count > 0;
    }

    public List<Notification> findDue() {
        return database.query("""
                SELECT ticket_code, user_id, attempts FROM confirmations
                WHERE sent_at IS NULL AND next_attempt <= CURRENT_TIMESTAMP
                ORDER BY next_attempt LIMIT 25
                """, (row, index) -> new Notification(
                row.getString("ticket_code"), row.getString("user_id"), row.getInt("attempts")));
    }

    public void scheduleRetry(String ticketNumber, Instant nextAttempt) {
        database.update("UPDATE confirmations SET attempts = attempts + 1, next_attempt = ? WHERE ticket_code = ?",
                nextAttempt, ticketNumber);
    }

    public void markSent(String ticketNumber) {
        database.update("UPDATE confirmations SET sent_at = CURRENT_TIMESTAMP WHERE ticket_code = ?", ticketNumber);
    }
}
