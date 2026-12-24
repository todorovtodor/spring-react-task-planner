package io.github.todorovtodor.taskplanner.service;

import io.github.todorovtodor.taskplanner.model.Task;
import io.github.todorovtodor.taskplanner.model.User;
import io.github.todorovtodor.taskplanner.repository.TaskRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.DateTimeException;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/** E-mails each user the evening before: open tasks that start tomorrow, by the clock of the task's own time zone. */
@Service
public class ReminderService {

    private static final Logger logger = LoggerFactory.getLogger(ReminderService.class);
    private static final int REMINDER_HOUR = 19;

    private final TaskRepository tasks;
    private final JavaMailSender mailSender;

    public ReminderService(TaskRepository tasks, JavaMailSender mailSender) {
        this.tasks = tasks;
        this.mailSender = mailSender;
    }

    /** Runs every hour, because 19:00 comes at a different moment in every time zone. */
    @Scheduled(cron = "0 0 * * * *")
    @Transactional(readOnly = true)
    public void sendReminders() {
        sendReminders(Instant.now());
    }

    void sendReminders(Instant now) {
        // "tomorrow" anywhere on Earth lies within these three UTC days; the exact check is isDueTomorrow
        LocalDateTime from = now.atOffset(ZoneOffset.UTC).toLocalDate().atStartOfDay();
        Map<User, List<Task>> tasksByUser =
                tasks.findByCompletedFalseAndStartTimeGreaterThanEqualAndStartTimeLessThan(from, from.plusDays(3)).stream()
                        .filter(task -> isDueTomorrow(task, now))
                        .collect(Collectors.groupingBy(Task::getUser));

        tasksByUser.forEach((user, userTasks) -> {
            try {
                mailSender.send(reminder(user, userTasks));
            } catch (Exception e) {
                logger.warn("Failed to send reminders for user {}: {}", user.getId(), e.getMessage());
            }
        });
    }

    private static boolean isDueTomorrow(Task task, Instant now) {
        ZonedDateTime local = now.atZone(zoneOf(task));
        return local.getHour() == REMINDER_HOUR
                && task.getStartTime().toLocalDate().equals(local.toLocalDate().plusDays(1));
    }

    private static ZoneId zoneOf(Task task) {
        try {
            return ZoneId.of(task.getTimeZone());
        } catch (DateTimeException | NullPointerException e) {
            return ZoneOffset.UTC; // rows saved before time zones were validated
        }
    }

    private static SimpleMailMessage reminder(User user, List<Task> userTasks) {
        String lines = userTasks.stream()
                .map(task -> " - " + task.getTitle() + " at " + task.getStartTime().toLocalTime() + "\n")
                .collect(Collectors.joining());

        SimpleMailMessage message = new SimpleMailMessage();
        message.setTo(user.getEmail());
        message.setSubject("Reminders: " + userTasks.size() + " task(s) due tomorrow");
        message.setText("Hello " + user.getUsername() + "!\n\nYou have " + userTasks.size() + " task(s) due on "
                + userTasks.get(0).getStartTime().toLocalDate() + ":\n" + lines + "\n— Task Planner");
        return message;
    }
}
