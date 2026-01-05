package com.example.todoapp.service;

import com.example.todoapp.model.Task;
import com.example.todoapp.model.User;
import com.example.todoapp.repository.TaskRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ReminderServiceTest {

    @Mock
    private TaskRepository taskRepo;

    @Mock
    private JavaMailSender mailSender;

    @InjectMocks
    private ReminderService reminderService;

    @Captor
    private ArgumentCaptor<SimpleMailMessage> messageCaptor;

    private User user;
    private Task task;

    @BeforeEach
    void setUp() {
        user = new User();
        user.setId(1L);
        user.setEmail("test@example.com");
        task = new Task();
        task.setId(10L);
        task.setTitle("Test Task");
        task.setUser(user);
    }

    @Test
    void sendDueDateReminders_NoTasks_NoMailSent() {
        LocalDateTime tomorrowStart = LocalDateTime.now().plusDays(1).withHour(0).withMinute(0).withSecond(0);
        LocalDateTime tomorrowEnd = tomorrowStart.plusDays(1);
        when(taskRepo.findByStartTimeBetween(tomorrowStart, tomorrowEnd)).thenReturn(Collections.emptyList());

        reminderService.reminderTransactional();

        verify(mailSender, never()).send(any(SimpleMailMessage.class));
    }

    @Test
    void sendDueDateReminders_TasksExist_MailsSent() {
        LocalDateTime tomorrowStart = LocalDateTime.now().plusDays(1).withHour(0).withMinute(0).withSecond(0);
        LocalDateTime tomorrowEnd = tomorrowStart.plusDays(1);
        when(taskRepo.findByStartTimeBetween(tomorrowStart, tomorrowEnd)).thenReturn(List.of(task));

        reminderService.reminderTransactional();

        verify(mailSender, times(1)).send(messageCaptor.capture());
        SimpleMailMessage sent = messageCaptor.getValue();
        assertThat(sent.getTo()).containsExactly("test@example.com");
        assertThat(sent.getSubject()).contains("Reminder: \"Test Task\" is due tomorrow");
        assertThat(sent.getText()).contains("Your task \"Test Task\" is due on " + tomorrowStart.toLocalDate() + ".");
        assertThat(sent.getText()).contains("— To-Do App");
    }
}