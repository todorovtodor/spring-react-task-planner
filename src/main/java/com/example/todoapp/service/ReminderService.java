package com.example.todoapp.service;

import com.example.todoapp.model.Task;
import com.example.todoapp.repository.TaskRepository;

import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

@Service
public class ReminderService {
    private final TaskRepository taskRepo;
    private final JavaMailSender mailSender;

    public ReminderService(TaskRepository taskRepo,
                           JavaMailSender mailSender) {
        this.taskRepo = taskRepo;
        this.mailSender = mailSender;
    }


    @Scheduled(cron = "0 0 8 * * * ")
    @Transactional(readOnly = true)
    public void scheduleReminders() {
        reminderTransactional();
    }

    public void reminderTransactional() {
        LocalDate tomorrow = LocalDate.now().plusDays(1);
        List<Task> tasks = taskRepo.findByDueDate(tomorrow);
        tasks.forEach(t -> {
            SimpleMailMessage msg = new SimpleMailMessage();
            msg.setTo(t.getUser().getEmail());
            msg.setSubject("Reminder: \"" + t.getTitle() + "\" is due tomorrow");
            msg.setText(
                    "Hello!\n\n" +
                            "Your task \"" + t.getTitle() + "\" is due on " + tomorrow + ".\n\n" +
                            "— To-Do App"
            );
            mailSender.send(msg);
        });
    }
}
