package za.ac.richfield.tmh.dao;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@Repository
public class ReminderDao {
    private final JdbcTemplate jdbcTemplate;

    public ReminderDao(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public void ensureReminderForDispatch(int dispatchId, LocalDateTime scheduledStart) {
        LocalDateTime remindAt = scheduledStart.minusMinutes(30);
        jdbcTemplate.update(
                """
                INSERT INTO reminders (dispatch_id, scheduled_for, status)
                VALUES (?, ?, 'PENDING')
                ON CONFLICT (dispatch_id) DO UPDATE SET scheduled_for = EXCLUDED.scheduled_for
                """,
                dispatchId, Timestamp.valueOf(remindAt));
    }

    public int processDueReminders() {
        List<Integer> dueDispatchIds = jdbcTemplate.queryForList(
                """
                SELECT r.dispatch_id
                FROM reminders r
                JOIN dispatches d ON d.id = r.dispatch_id
                WHERE r.status = 'PENDING'
                  AND d.status = 'SCHEDULED'
                  AND r.scheduled_for <= CURRENT_TIMESTAMP
                """, Integer.class);
        for (Integer dispatchId : dueDispatchIds) {
            jdbcTemplate.update(
                    "UPDATE reminders SET status = 'SENT', sent_at = CURRENT_TIMESTAMP WHERE dispatch_id = ? AND status = 'PENDING'",
                    dispatchId);
        }
        return dueDispatchIds.size();
    }

    public List<Map<String, Object>> findAllReminders() {
        return jdbcTemplate.queryForList(
                """
                SELECT r.reminder_id, r.dispatch_id, d.policyholder_name, d.pickup_address,
                       dr.first_name || ' ' || dr.last_name AS driver_name,
                       r.scheduled_for, r.status, r.sent_at
                FROM reminders r
                JOIN dispatches d ON d.id = r.dispatch_id
                JOIN drivers dr ON dr.driver_id = d.driver_id
                ORDER BY r.scheduled_for DESC
                """);
    }
}
