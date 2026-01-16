package com.example.todoapp.service;

import com.example.todoapp.model.Task;
import com.example.todoapp.model.User;
import com.example.todoapp.repository.TaskRepository;

import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class ReminderService {
    private final TaskRepository taskRepo;
    private final JavaMailSender mailSender;

    public ReminderService(TaskRepository taskRepo,
                           Optional<JavaMailSender> mailSender) {
        this.taskRepo = taskRepo;
        this.mailSender = mailSender.orElse(null);
    }

    // Run daily at 19:00 server time to remind for tomorrow's tasks
    @Scheduled(cron = "0 0 19 * * *") // every day at 19:00
    @Transactional(readOnly = true)
    public void scheduleReminders() {
        reminderTransactional();
    }

    public void reminderTransactional() {
        if (mailSender == null) {
            return; 
        }

        LocalDateTime tomorrowStart = LocalDateTime.now().plusDays(1).withHour(0).withMinute(0).withSecond(0);
        LocalDateTime tomorrowEnd = tomorrowStart.plusDays(1);
        List<Task> tasks = taskRepo.findByStartTimeBetween(tomorrowStart, tomorrowEnd);
        Map<User, List<Task>> tasksByUser = tasks.stream()
                .filter(t -> t.getUser() != null)
                .collect(Collectors.groupingBy(Task::getUser));

        tasksByUser.forEach((user, userTasks) -> {
            try {
                StringBuilder body = new StringBuilder();
                // Prefer username; fall back to email; last resort "there"
                String displayName = Optional.ofNullable(user.getUsername())
                    .filter(name -> !name.isBlank())
                    .orElseGet(() -> Optional.ofNullable(user.getEmail()).orElse("there"));

                body.append("Hello ")
                    .append(displayName)
                    .append("!\n\n")
                        .append("You have ")
                        .append(userTasks.size())
                        .append(" task(s) due on ")
                        .append(tomorrowStart.toLocalDate())
                        .append(":\n");

                userTasks.forEach(task -> body.append(" - ")
                        .append(task.getTitle())
                        .append(task.getStartTime() != null ? " at " + task.getStartTime().toLocalTime() : "")
                        .append("\n"));

                body.append("\n— To-Do App");

                SimpleMailMessage msg = new SimpleMailMessage();
                msg.setTo(user.getEmail());
                msg.setSubject("Reminders: " + userTasks.size() + " task(s) due tomorrow");
                msg.setText(body.toString());
                mailSender.send(msg);
            } catch (Exception e) {
                System.err.println("Failed to send reminders for user " + user.getId() + ": " + e.getMessage());
            }
        });
    }
}
