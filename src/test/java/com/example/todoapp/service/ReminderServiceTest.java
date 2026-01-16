package com.example.todoapp.service;

import com.example.todoapp.model.Task;
import com.example.todoapp.model.User;
import com.example.todoapp.repository.TaskRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ReminderServiceTest {

    @Mock
    private TaskRepository taskRepo;

    @Mock
    private JavaMailSender mailSender;

    private ReminderService reminderService;

    @Captor
    private ArgumentCaptor<SimpleMailMessage> messageCaptor;

    private User user;
    private Task task;

    @BeforeEach
    void setUp() {
        reminderService = new ReminderService(taskRepo, Optional.of(mailSender));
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
        when(taskRepo.findByStartTimeBetween(any(), any())).thenReturn(Collections.emptyList());

        reminderService.reminderTransactional();

        verify(mailSender, never()).send(any(SimpleMailMessage.class));
    }

    @Test
    void sendDueDateReminders_TasksExist_GroupedPerUser() {
        Task task2 = new Task();
        task2.setId(11L);
        task2.setTitle("Another Task");
        task2.setUser(user);
        task2.setStartTime(LocalDateTime.now().plusDays(1).withHour(9));

        when(taskRepo.findByStartTimeBetween(any(), any())).thenReturn(List.of(task, task2));

        reminderService.reminderTransactional();

        verify(mailSender, times(1)).send(messageCaptor.capture());
        SimpleMailMessage sent = messageCaptor.getValue();
        assertThat(sent.getTo()).containsExactly("test@example.com");
        assertThat(sent.getSubject()).contains("Reminders: 2 task(s) due tomorrow");
        assertThat(sent.getText()).contains("Test Task");
        assertThat(sent.getText()).contains("Another Task");
        assertThat(sent.getText()).contains("— To-Do App");
    }
}