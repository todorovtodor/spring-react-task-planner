package io.github.todorovtodor.taskplanner.service;

import io.github.todorovtodor.taskplanner.model.Task;
import io.github.todorovtodor.taskplanner.model.User;
import io.github.todorovtodor.taskplanner.repository.TaskRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

/**
 * Transactional outbox between tasks and Google Calendar. A task change and the note "this event is out of date"
 * commit together, so neither a crash nor an unreachable Google loses a change, and no request waits for Google.
 * <p>
 * An entry names an event, not an operation: the job brings the event in line with the task as it is now.
 * Repeating an entry is therefore harmless, and several changes of one task collapse into one call.
 */
@Service
public class CalendarOutbox {

    private static final Logger logger = LoggerFactory.getLogger(CalendarOutbox.class);
    private static final int MAX_ATTEMPTS = 10; // the last one comes about 8.5 hours after the first

    private final JdbcClient jdbc;
    private final TaskRepository tasks;
    private final GoogleCalendarService google;

    public CalendarOutbox(JdbcClient jdbc, TaskRepository tasks, GoogleCalendarService google) {
        this.jdbc = jdbc;
        this.tasks = tasks;
        this.google = google;
    }

    /** Must run in the transaction that changes the task. */
    @Transactional(propagation = Propagation.MANDATORY)
    public void enqueue(User user, String eventId) {
        jdbc.sql("""
                INSERT INTO calendar_outbox (event_id, user_id) VALUES (:eventId, :userId)
                ON CONFLICT (event_id) DO UPDATE
                SET version = calendar_outbox.version + 1, attempts = 0, next_attempt_at = now()""")
                .param("eventId", eventId)
                .param("userId", user.getId())
                .update();
    }

    // ponytail: entries go one by one, and two app instances could send two quick changes of one task out of
    // order. Before running several instances, make enqueue keep a running claim's next_attempt_at.
    @Scheduled(initialDelayString = "${app.calendar-sync-interval}", fixedDelayString = "${app.calendar-sync-interval}")
    public void syncDueEvents() {
        for (Optional<Entry> entry = claimNext(); entry.isPresent(); entry = claimNext()) {
            sync(entry.get());
        }
    }

    /**
     * Claiming already schedules the next attempt (after 1, 2, 4... minutes), so a failure or a crash during the
     * call needs no clean-up. No transaction or lock is held while Google answers.
     */
    private Optional<Entry> claimNext() {
        return jdbc.sql("""
                UPDATE calendar_outbox o
                SET attempts = attempts + 1, next_attempt_at = now() + interval '1 minute' * power(2, attempts)
                FROM users u
                WHERE u.id = o.user_id AND o.event_id = (
                    SELECT event_id FROM calendar_outbox
                    WHERE next_attempt_at <= now() AND attempts < :maxAttempts
                    ORDER BY next_attempt_at LIMIT 1 FOR UPDATE SKIP LOCKED)
                RETURNING o.event_id, o.version, o.attempts, u.username""")
                .param("maxAttempts", MAX_ATTEMPTS)
                .query(Entry.class)
                .optional();
    }

    private void sync(Entry entry) {
        try {
            Optional<Task> task = tasks.findByCalendarEventId(entry.eventId());
            if (task.isPresent()) {
                google.saveEvent(entry.username(), task.get());
            } else {
                google.deleteEvent(entry.username(), entry.eventId());
            }
            // a change made during the call has raised the version, and its entry stays for the next round
            jdbc.sql("DELETE FROM calendar_outbox WHERE event_id = :eventId AND version = :version")
                    .param("eventId", entry.eventId())
                    .param("version", entry.version())
                    .update();
        } catch (Exception e) {
            logger.warn("Calendar event {}: attempt {} of {} failed: {}",
                    entry.eventId(), entry.attempts(), MAX_ATTEMPTS, e.getMessage());
        }
    }

    private record Entry(String eventId, long version, int attempts, String username) {}
}
