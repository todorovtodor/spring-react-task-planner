package com.example.todoapp.service;

import com.example.todoapp.model.Task;
import com.example.todoapp.repository.TaskRepository;

import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Service
public class ReminderService {
    private final TaskRepository taskRepo;
    private final JavaMailSender mailSender;

    public ReminderService(TaskRepository taskRepo,
                           Optional<JavaMailSender> mailSender) {
        this.taskRepo = taskRepo;
        this.mailSender = mailSender.orElse(null);
    }


    @Scheduled(cron = "0 0 8 * * * ")
    @Transactional(readOnly = true)
    public void scheduleReminders() {
        reminderTransactional();
    }

    public void reminderTransactional() {
        if (mailSender == null) {
            return; // Email service not configured
        }
        // Find tasks starting tomorrow
        LocalDateTime tomorrowStart = LocalDateTime.now().plusDays(1).withHour(0).withMinute(0).withSecond(0);
        LocalDateTime tomorrowEnd = tomorrowStart.plusDays(1);
        List<Task> tasks = taskRepo.findByStartTimeBetween(tomorrowStart, tomorrowEnd);
        tasks.forEach(t -> {
            try {
                SimpleMailMessage msg = new SimpleMailMessage();
                msg.setTo(t.getUser().getEmail());
                msg.setSubject("Reminder: \"" + t.getTitle() + "\" is due tomorrow");
                msg.setText(
                        "Hello!\n\n" +
                                "Your task \"" + t.getTitle() + "\" is due on " + tomorrowStart.toLocalDate() + ".\n\n" +
                                "— To-Do App"
                );
                mailSender.send(msg);
            } catch (Exception e) {
                // Log but don't fail if email sending fails
                System.err.println("Failed to send reminder for task " + t.getId() + ": " + e.getMessage());
            }
        });
    }
}
